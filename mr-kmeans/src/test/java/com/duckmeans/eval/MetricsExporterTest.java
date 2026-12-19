package com.duckmeans.eval;

import com.duckmeans.kmeans.CentroidIO;
import com.duckmeans.kmeans.CentroidInitTool;
import com.duckmeans.kmeans.KMeansDriver;
import com.duckmeans.model.SparseVectorWritable;
import com.duckmeans.prep.PrepareDataTool;
import com.duckmeans.tfidf.CleanAndDfJob;
import com.duckmeans.tfidf.TfIdfVectorizeJob;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.SequenceFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetricsExporterTest {

    private static final Gson GSON = new Gson();

    @TempDir
    java.nio.file.Path tempDir;

    @Test
    void syntheticTwoClusterFixtureComputesExactExternalAndValidInternalMetrics() throws Exception {
        Configuration conf = newLocalConf();
        java.nio.file.Path root = tempDir.resolve("syn");
        Files.createDirectories(root);

        // 4 vocab terms: 0=java, 1=spring, 2=python, 3=django
        java.nio.file.Path vocabFile = root.resolve("vocab.tsv");
        writeLines(vocabFile, Arrays.asList(
                "java\t0\t5\t1.5",
                "spring\t1\t5\t1.4",
                "python\t2\t5\t1.5",
                "django\t3\t5\t1.4"
        ));

        // 10 vectors total:
        // Cluster 0 (docs 1..5): 4 pure java docs + 1 untagged doc (doc 5)
        // Cluster 1 (docs 6..10): 4 pure python docs + 1 multi-tag java+python doc (doc 10)
        // Vectors within each cluster have slight realistic variation so DBI > 0.
        List<SparseVectorWritable> vecs = Arrays.asList(
                unitVec(new int[]{0, 1}, new float[]{0.98f, 0.20f}),
                unitVec(new int[]{0, 1}, new float[]{0.95f, 0.31f}),
                unitVec(new int[]{0, 1}, new float[]{0.99f, 0.14f}),
                unitVec(new int[]{0, 1}, new float[]{0.92f, 0.39f}),
                unitVec(new int[]{0, 1}, new float[]{0.96f, 0.28f}), // doc 5: untagged
                unitVec(new int[]{2, 3}, new float[]{0.98f, 0.20f}),
                unitVec(new int[]{2, 3}, new float[]{0.95f, 0.31f}),
                unitVec(new int[]{2, 3}, new float[]{0.99f, 0.14f}),
                unitVec(new int[]{2, 3}, new float[]{0.92f, 0.39f}),
                unitVec(new int[]{2, 3}, new float[]{0.96f, 0.28f})  // doc 10: java + python
        );
        Path vectorsSeqDir = toHadoopPath(root.resolve("vectors"));
        writeSyntheticVectors(conf, vectorsSeqDir, vecs);

        // Centroids matching Cluster 0 and Cluster 1
        double[][] centroids = new double[2][4];
        centroids[0][0] = 0.96;
        centroids[0][1] = 0.28;
        CentroidIO.l2Normalize(centroids[0]);
        centroids[1][2] = 0.96;
        centroids[1][3] = 0.28;
        CentroidIO.l2Normalize(centroids[1]);
        Path centroidsPath = toHadoopPath(root.resolve("centroids.tsv"));
        CentroidIO.writeCentroidsDense(centroidsPath, conf, centroids);

        // questions.tsv (id\tyear\tscore\ttitle\tbody)
        java.nio.file.Path questionsTsv = root.resolve("questions.tsv");
        List<String> questionLines = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            String topic = i <= 5 ? "Java Spring question " + i : "Python Django question " + i;
            questionLines.add(i + "\t" + (2013 + (i % 4)) + "\t" + (i * 2) + "\t" + topic + "\tBody text " + i);
        }
        writeLines(questionsTsv, questionLines);

        // tags.csv (header Id,Tag + doc 5 untagged + doc 10 multi-tag + non-existent doc 999)
        java.nio.file.Path tagsCsv = root.resolve("tags.csv");
        writeLines(tagsCsv, Arrays.asList(
                "Id,Tag",
                "1,java",
                "2,java",
                "3,java",
                "4,java",
                "6,python",
                "7,python",
                "8,python",
                "9,python",
                "10,java",
                "10,python",
                "999,csharp"
        ));

        Path assignDir = toHadoopPath(root.resolve("assign"));
        long assigned = ClusterAssignJob.run(conf, vectorsSeqDir, centroidsPath, assignDir);
        assertEquals(10L, assigned);

        Path tagCountsDir = toHadoopPath(root.resolve("tag-counts"));
        TagJoinEvalJob.run(conf, assignDir, toHadoopPath(tagsCsv), tagCountsDir);

        // Optional cluster_labels.json
        java.nio.file.Path labelsPath = root.resolve("cluster_labels.json");
        Map<String, String> customLabels = new HashMap<>();
        customLabels.put("0", "Java Backend");
        customLabels.put("1", "Python Web");
        Files.write(labelsPath, GSON.toJson(customLabels).getBytes(StandardCharsets.UTF_8));

        List<KMeansDriver.IterationMetrics> iterList = Collections.singletonList(
                new KMeansDriver.IterationMetrics(1, 0.25, 0.0, 120L, 10L, 2L, 100L, 0L, 0L, 80L, 0)
        );
        KMeansDriver.KMeansRunResult runResult = new KMeansDriver.KMeansRunResult(
                centroidsPath, 1, true, 0.0, iterList
        );
        MetricsExporter.RunMetadata meta = new MetricsExporter.RunMetadata(
                10, "2013-2016", 2026L, 4, 2, "kmeans++", "inmapper", 120L
        );

        java.nio.file.Path webDataDir = root.resolve("web-data");
        MetricsExporter.EvalMetrics eval = MetricsExporter.exportRunMetrics(
                conf,
                vectorsSeqDir,
                toHadoopPath(questionsTsv),
                toHadoopPath(vocabFile),
                centroidsPath,
                assignDir,
                tagCountsDir,
                runResult,
                meta,
                toHadoopPath(labelsPath),
                toHadoopPath(webDataDir)
        );

        // Single-label proxy subset = 8 docs (docs 1..4 java, docs 6..9 python)
        assertEquals(8, eval.getSingleLabelProxyCount());
        assertEquals(10, eval.getTotalEvaluatedDocs());
        assertEquals(1.0, eval.getPurity(), 1e-6);
        assertEquals(1.0, eval.getNmi(), 1e-6);
        assertEquals(1.0, eval.getAri(), 1e-6);
        assertEquals(1.0, eval.getVMeasure(), 1e-6);

        assertTrue(eval.getSilhouette() >= -1.0 && eval.getSilhouette() <= 1.0);
        assertTrue(eval.getSilhouette() > 0.5, "Well-separated clusters must have Silhouette > 0.5, got " + eval.getSilhouette());
        assertTrue(eval.getDaviesBouldin() > 0.0, "Davies-Bouldin Index must be > 0, got " + eval.getDaviesBouldin());
        assertTrue(eval.getCosineInertia() > 0.0);

        // Verify JSON files and multi-tag / untagged handling
        assertTrue(Files.exists(webDataDir.resolve("summary.json")));
        assertTrue(Files.exists(webDataDir.resolve("clusters.json")));
        assertTrue(Files.exists(webDataDir.resolve("heatmap.json")));

        JsonObject summaryJson = parseJsonObject(webDataDir.resolve("summary.json"));
        assertEquals(10, summaryJson.get("totalEvaluatedDocs").getAsInt());
        assertEquals(8, summaryJson.get("singleLabelProxyCount").getAsInt());
        assertEquals(1.0, summaryJson.get("purity").getAsDouble(), 1e-6);
        assertEquals(2, summaryJson.get("kSelected").getAsInt());

        JsonObject clustersJson = parseJsonObject(webDataDir.resolve("clusters.json"));
        assertEquals(2, clustersJson.get("k").getAsInt());
        JsonArray clustersArr = clustersJson.getAsJsonArray("clusters");
        assertEquals(2, clustersArr.size());

        JsonObject c0 = clustersArr.get(0).getAsJsonObject();
        JsonObject c1 = clustersArr.get(1).getAsJsonObject();
        assertEquals("Java Backend", c0.get("label").getAsString());
        assertEquals("Python Web", c1.get("label").getAsString());
        assertEquals(5, c0.get("size").getAsInt()); // includes untagged doc 5
        assertEquals(5, c1.get("size").getAsInt()); // includes multi-tag doc 10

        // Cluster 1 Top-Tags must include python (5) and java (1 from multi-tag doc 10)
        Map<String, Integer> c1TagMap = new HashMap<>();
        for (JsonElement el : c1.getAsJsonArray("topTags")) {
            JsonObject obj = el.getAsJsonObject();
            c1TagMap.put(obj.get("tag").getAsString(), obj.get("count").getAsInt());
        }
        assertEquals(5, c1TagMap.get("python"));
        assertEquals(1, c1TagMap.get("java"));

        // Heatmap counts multi-tag doc properly
        JsonObject heatmapJson = parseJsonObject(webDataDir.resolve("heatmap.json"));
        assertEquals(2, heatmapJson.getAsJsonArray("clusterIds").size());
        assertFalse(heatmapJson.getAsJsonArray("tags").contains(GSON.toJsonTree("csharp")));

        // Verify Phase 1 + Phase 2 helper outputs
        java.nio.file.Path phase1Dir = root.resolve("phase1");
        MetricsExporter.exportPhase1KSweep(
                Collections.singletonList(new MetricsExporter.KSweepEntry(eval, clustersJson, 120L)),
                toHadoopPath(phase1Dir)
        );
        assertTrue(Files.exists(phase1Dir.resolve("ksweep_summary.md")));
        assertTrue(Files.exists(phase1Dir.resolve("ksweep_candidates.json")));
        assertTrue(Files.exists(phase1Dir.resolve("cluster_labels_template.json")));

        MetricsExporter.exportKSweepJson(
                Collections.singletonList(MetricsExporter.KSweepCandidate.fromEval(eval, 120L)),
                toHadoopPath(webDataDir)
        );
        assertTrue(Files.exists(webDataDir.resolve("k_sweep.json")));

        MetricsExporter.ShuffleBenchmarkEntry shuffleEntry = MetricsExporter.buildShuffleBenchmarkEntry(
                "inmapper", iterList, eval.getCosineInertia(), 0.0
        );
        MetricsExporter.InitBenchmarkEntry initEntry = MetricsExporter.buildInitBenchmarkEntry(
                "kmeans++", true, iterList, eval.getCosineInertia(), eval.getPurity(), eval.getNmi()
        );
        MetricsExporter.exportBenchmarksJson(
                2,
                Collections.singletonList(shuffleEntry),
                Collections.singletonList(initEntry),
                toHadoopPath(webDataDir)
        );
        assertTrue(Files.exists(webDataDir.resolve("benchmarks.json")));

        MetricsExporter.copyArtifactsForWebData(
                conf, toHadoopPath(vocabFile), centroidsPath, toHadoopPath(webDataDir)
        );
        assertTrue(Files.exists(webDataDir.resolve("vocab.tsv")));
        assertTrue(Files.exists(webDataDir.resolve("centroids_final.tsv")));
    }

    @Test
    void smokePipelineAssignJoinAndExportProduceExpectedTopListsAndDefaultLabels() throws Exception {
        Configuration conf = newLocalConf();
        java.nio.file.Path smokeQuestions = resolveSmokeFile("Questions.csv");
        java.nio.file.Path smokeTags = resolveSmokeFile("Tags.csv");

        java.nio.file.Path prepDir = tempDir.resolve("smoke-prep");
        java.nio.file.Path questionsTsv = prepDir.resolve("questions.tsv");
        java.nio.file.Path filteredTagsCsv = prepDir.resolve("tags.csv");

        PrepareDataTool.run(smokeQuestions, smokeTags, questionsTsv, filteredTagsCsv, 200, 2026L, 2013, 2016, 1);

        Path cleanedDocsDir = toHadoopPath(tempDir.resolve("smoke-cleaned"));
        Path dfTempDir = toHadoopPath(tempDir.resolve("smoke-df"));
        Path vocabOutFile = toHadoopPath(tempDir.resolve("smoke-vocab/vocab.tsv"));
        Path vectorsSeqDir = toHadoopPath(tempDir.resolve("smoke-vectors"));

        long totalValidDocs = CleanAndDfJob.run(conf, toHadoopPath(questionsTsv), cleanedDocsDir, dfTempDir, vocabOutFile, 500, 2);
        long vectorizedDocs = TfIdfVectorizeJob.run(conf, cleanedDocsDir, vocabOutFile, vectorsSeqDir, totalValidDocs);
        int vocabSize = Files.readAllLines(tempDir.resolve("smoke-vocab/vocab.tsv"), StandardCharsets.UTF_8).size();

        int k = 4;
        Path initFile = toHadoopPath(tempDir.resolve("smoke-init/centroids.tsv"));
        CentroidInitTool.initCentroids(conf, vectorsSeqDir, initFile, k, "kmeans++", 10_000, 2026L);

        Path runDir = toHadoopPath(tempDir.resolve("smoke-run"));
        KMeansDriver.KMeansRunResult runResult = KMeansDriver.run(
                conf, vectorsSeqDir, initFile, runDir, k, vocabSize, "inmapper", 1e-4, 10
        );

        Path assignDir = toHadoopPath(tempDir.resolve("smoke-assign"));
        long assigned = ClusterAssignJob.run(conf, vectorsSeqDir, runResult.getFinalCentroidsFile(), assignDir);
        assertEquals(vectorizedDocs, assigned);

        Path tagCountsDir = toHadoopPath(tempDir.resolve("smoke-tag-counts"));
        TagJoinEvalJob.run(conf, assignDir, toHadoopPath(filteredTagsCsv), tagCountsDir);

        // Verify tagCountsDir has non-empty clusterId\ttag\tcount lines
        List<String> tagCountLines = readPartTextLines(conf, tagCountsDir);
        assertFalse(tagCountLines.isEmpty(), "TagJoinEvalJob must produce clusterId\\ttag\\tcount lines");
        for (String line : tagCountLines) {
            String[] parts = line.split("\t");
            assertEquals(3, parts.length, "Expected 3 columns in tag count output: " + line);
            assertTrue(Integer.parseInt(parts[2]) > 0);
        }

        // Export without cluster_labels.json so default "Cụm X (topTag)" labels are generated
        java.nio.file.Path webDataDir = tempDir.resolve("smoke-web-data");
        MetricsExporter.RunMetadata meta = new MetricsExporter.RunMetadata(
                200, "2013-2016", 2026L, vocabSize, k, "kmeans++", "inmapper", 500L
        );
        MetricsExporter.EvalMetrics eval = MetricsExporter.exportRunMetrics(
                conf,
                vectorsSeqDir,
                toHadoopPath(questionsTsv),
                vocabOutFile,
                runResult.getFinalCentroidsFile(),
                assignDir,
                tagCountsDir,
                runResult,
                meta,
                null,
                toHadoopPath(webDataDir)
        );

        assertEquals((int) vectorizedDocs, eval.getTotalEvaluatedDocs());
        assertTrue(eval.getSilhouette() >= -1.0 && eval.getSilhouette() <= 1.0);
        assertTrue(eval.getDaviesBouldin() > 0.0);
        assertTrue(eval.getPurity() >= 0.0 && eval.getPurity() <= 1.0);
        if (eval.getSingleLabelProxyCount() > 0) {
            assertTrue(eval.getPurity() > 0.0);
        }
        assertTrue(eval.getNmi() >= 0.0 && eval.getNmi() <= 1.0);
        assertTrue(eval.getVMeasure() >= 0.0 && eval.getVMeasure() <= 1.0);

        JsonObject clustersJson = parseJsonObject(webDataDir.resolve("clusters.json"));
        JsonArray clusters = clustersJson.getAsJsonArray("clusters");
        assertEquals(k, clusters.size());

        for (JsonElement el : clusters) {
            JsonObject cluster = el.getAsJsonObject();
            int size = cluster.get("size").getAsInt();
            assertTrue(size > 0, "Expected non-empty smoke cluster");
            assertTrue(cluster.get("label").getAsString().startsWith("Cụm "),
                    "Default label must start with 'Cụm ', got: " + cluster.get("label").getAsString());

            JsonArray topKeywords = cluster.getAsJsonArray("topKeywords");
            assertEquals(15, topKeywords.size(), "Expected Top-15 keywords per cluster");

            JsonArray topTags = cluster.getAsJsonArray("topTags");
            assertFalse(topTags.isEmpty());
            assertTrue(topTags.size() <= 10, "Expected at most Top-10 tags per cluster");

            JsonArray repQuestions = cluster.getAsJsonArray("representativeQuestions");
            assertEquals(Math.min(5, size), repQuestions.size(), "Expected Top-5 representative questions");
            for (JsonElement qEl : repQuestions) {
                JsonObject q = qEl.getAsJsonObject();
                assertNotNull(q.get("title").getAsString());
                assertFalse(q.get("title").getAsString().isEmpty());
                assertTrue(q.get("cosineSim").getAsDouble() > 0.0);
            }
        }
    }

    private static SparseVectorWritable unitVec(int[] idx, float[] val) {
        SparseVectorWritable v = new SparseVectorWritable(idx, val);
        v.l2Normalize();
        return v;
    }

    private static void writeSyntheticVectors(Configuration conf, Path vectorsDir, List<SparseVectorWritable> vecs)
            throws IOException {
        FileSystem fs = FileSystem.get(vectorsDir.toUri(), conf);
        fs.mkdirs(vectorsDir);
        Path partFile = new Path(vectorsDir, "part-m-00000");
        try (SequenceFile.Writer writer = SequenceFile.createWriter(
                conf,
                SequenceFile.Writer.file(partFile),
                SequenceFile.Writer.keyClass(IntWritable.class),
                SequenceFile.Writer.valueClass(SparseVectorWritable.class))) {
            for (int i = 0; i < vecs.size(); i++) {
                writer.append(new IntWritable(i + 1), vecs.get(i));
            }
        }
    }

    private static List<String> readPartTextLines(Configuration conf, Path dir) throws IOException {
        FileSystem fs = FileSystem.get(dir.toUri(), conf);
        List<String> lines = new ArrayList<>();
        for (FileStatus st : fs.listStatus(dir)) {
            String name = st.getPath().getName();
            if (!st.isFile() || name.startsWith("_") || name.startsWith(".")) {
                continue;
            }
            lines.addAll(Files.readAllLines(java.nio.file.Paths.get(st.getPath().toUri()), StandardCharsets.UTF_8));
        }
        return lines;
    }

    private static void writeLines(java.nio.file.Path path, List<String> lines) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }
        }
    }

    private static JsonObject parseJsonObject(java.nio.file.Path path) throws IOException {
        String content = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        return JsonParser.parseString(content).getAsJsonObject();
    }

    private static Configuration newLocalConf() {
        Configuration conf = new Configuration(false);
        conf.set("fs.defaultFS", "file:///");
        conf.set("mapreduce.framework.name", "local");
        return conf;
    }

    private static Path toHadoopPath(java.nio.file.Path path) {
        return new Path(path.toAbsolutePath().toUri());
    }

    private static java.nio.file.Path resolveSmokeFile(String fileName) {
        java.nio.file.Path direct = java.nio.file.Paths.get("data", "smoke", fileName);
        if (Files.exists(direct)) {
            return direct;
        }
        java.nio.file.Path fromModule = java.nio.file.Paths.get("..", "data", "smoke", fileName);
        if (Files.exists(fromModule)) {
            return fromModule;
        }
        throw new IllegalStateException("Cannot locate smoke fixture file: " + fileName);
    }
}
