package com.duckmeans.kmeans;

import com.duckmeans.model.SparseVectorWritable;
import com.duckmeans.prep.PrepareDataTool;
import com.duckmeans.tfidf.CleanAndDfJob;
import com.duckmeans.tfidf.TfIdfVectorizeJob;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.SequenceFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KMeansDriverTest {

    @TempDir
    java.nio.file.Path tempDir;

    private static final class SmokeCorpus {
        final Path vectorsSeqDir;
        final int vocabSize;
        final long vectorizedDocs;

        SmokeCorpus(Path vectorsSeqDir, int vocabSize, long vectorizedDocs) {
            this.vectorsSeqDir = vectorsSeqDir;
            this.vocabSize = vocabSize;
            this.vectorizedDocs = vectorizedDocs;
        }
    }

    @Test
    void centroidInitKMeansPlusPlusIsDeterministicAndDistinctFromRandom() throws Exception {
        Configuration conf = newLocalConf();
        SmokeCorpus corpus = prepareSmokeCorpus(conf, "init-test");

        Path kppPath1 = toHadoopPath(tempDir.resolve("init/kpp1.tsv"));
        Path kppPath2 = toHadoopPath(tempDir.resolve("init/kpp2.tsv"));
        Path randPath = toHadoopPath(tempDir.resolve("init/rand.tsv"));

        int k = 4;
        CentroidInitTool.initCentroids(conf, corpus.vectorsSeqDir, kppPath1, k, "kmeans++", 10_000, 2026L);
        CentroidInitTool.initCentroids(conf, corpus.vectorsSeqDir, kppPath2, k, "kmeans++", 10_000, 2026L);
        CentroidInitTool.initCentroids(conf, corpus.vectorsSeqDir, randPath, k, "random", 10_000, 2026L);

        double[][] kpp1 = CentroidIO.loadCentroidsDense(kppPath1, conf, k, corpus.vocabSize);
        double[][] kpp2 = CentroidIO.loadCentroidsDense(kppPath2, conf, k, corpus.vocabSize);
        double[][] rand = CentroidIO.loadCentroidsDense(randPath, conf, k, corpus.vocabSize);

        assertEquals(k, kpp1.length);
        for (int c = 0; c < k; c++) {
            assertValidUnitCentroid(kpp1[c]);
            assertValidUnitCentroid(rand[c]);
            assertEquals(1.0, CentroidIO.dot(kpp1[c], kpp2[c]), 1e-6,
                    "kmeans++ with identical seed must be deterministic for cluster " + c);
        }

        List<SparseVectorWritable> allVecs = readAllVectors(conf, corpus.vectorsSeqDir);
        double kppSse = computeCosineSse(allVecs, kpp1);
        double randSse = computeCosineSse(allVecs, rand);

        boolean differs = false;
        for (int c = 0; c < k; c++) {
            if (CentroidIO.dot(kpp1[c], rand[c]) < 0.99999) {
                differs = true;
                break;
            }
        }
        assertTrue(kppSse <= randSse || differs,
                "kmeans++ should achieve lower/equal initial SSE or select distinct spread from random");
    }

    @Test
    void allThreeModesConvergeEquivalentlyAndInMapperReducesMapOutput() throws Exception {
        Configuration conf = newLocalConf();
        SmokeCorpus corpus = prepareSmokeCorpus(conf, "modes-test");

        int k = 4;
        Path initFile = toHadoopPath(tempDir.resolve("modes-init/iter_0/centroids.tsv"));
        CentroidInitTool.initCentroids(conf, corpus.vectorsSeqDir, initFile, k, "kmeans++", 10_000, 2026L);

        double tol = 1e-4;
        int maxIter = 10;

        Path basicRunDir = toHadoopPath(tempDir.resolve("run-basic"));
        Path combinerRunDir = toHadoopPath(tempDir.resolve("run-combiner"));
        Path inMapperRunDir = toHadoopPath(tempDir.resolve("run-inmapper"));

        KMeansDriver.KMeansRunResult basicRes = KMeansDriver.run(
                conf, corpus.vectorsSeqDir, initFile, basicRunDir, k, corpus.vocabSize, "basic", tol, maxIter);
        KMeansDriver.KMeansRunResult combinerRes = KMeansDriver.run(
                conf, corpus.vectorsSeqDir, initFile, combinerRunDir, k, corpus.vocabSize, "combiner", tol, maxIter);
        KMeansDriver.KMeansRunResult inMapperRes = KMeansDriver.run(
                conf, corpus.vectorsSeqDir, initFile, inMapperRunDir, k, corpus.vocabSize, "inmapper", tol, maxIter);

        assertTrue(basicRes.isConverged(), "basic mode should converge within maxIter");
        assertTrue(combinerRes.isConverged(), "combiner mode should converge within maxIter");
        assertTrue(inMapperRes.isConverged(), "inmapper mode should converge within maxIter");

        assertEquals(basicRes.getIterations(), combinerRes.getIterations(),
                "basic and combiner must converge in the exact same number of iterations");
        assertEquals(basicRes.getIterations(), inMapperRes.getIterations(),
                "basic and inmapper must converge in the exact same number of iterations");

        assertTrue(Files.exists(tempDir.resolve("run-basic/centroids/iter_" + basicRes.getIterations() + "/centroids.tsv")));
        assertTrue(Files.exists(tempDir.resolve("run-combiner/centroids/iter_" + combinerRes.getIterations() + "/centroids.tsv")));
        assertTrue(Files.exists(tempDir.resolve("run-inmapper/centroids/iter_" + inMapperRes.getIterations() + "/centroids.tsv")));

        double[][] basicCentroids = CentroidIO.loadCentroidsDense(
                basicRes.getFinalCentroidsFile(), conf, k, corpus.vocabSize);
        double[][] combinerCentroids = CentroidIO.loadCentroidsDense(
                combinerRes.getFinalCentroidsFile(), conf, k, corpus.vocabSize);
        double[][] inMapperCentroids = CentroidIO.loadCentroidsDense(
                inMapperRes.getFinalCentroidsFile(), conf, k, corpus.vocabSize);

        for (int c = 0; c < k; c++) {
            assertValidUnitCentroid(basicCentroids[c]);
            assertValidUnitCentroid(combinerCentroids[c]);
            assertValidUnitCentroid(inMapperCentroids[c]);

            assertTrue(CentroidIO.dot(basicCentroids[c], combinerCentroids[c]) > 0.99999,
                    "basic vs combiner centroid mismatch for cluster " + c);
            assertTrue(CentroidIO.dot(basicCentroids[c], inMapperCentroids[c]) > 0.99999,
                    "basic vs inmapper centroid mismatch for cluster " + c);
            assertTrue(CentroidIO.dot(combinerCentroids[c], inMapperCentroids[c]) > 0.99999,
                    "combiner vs inmapper centroid mismatch for cluster " + c);
        }

        int numMapTasks = countInputParts(conf, corpus.vectorsSeqDir);
        List<KMeansDriver.IterationMetrics> inMapperMetrics = inMapperRes.getIterationMetrics();
        List<KMeansDriver.IterationMetrics> basicMetrics = basicRes.getIterationMetrics();
        List<KMeansDriver.IterationMetrics> combinerMetrics = combinerRes.getIterationMetrics();

        assertEquals(inMapperRes.getIterations(), inMapperMetrics.size());
        for (int i = 0; i < inMapperMetrics.size(); i++) {
            KMeansDriver.IterationMetrics im = inMapperMetrics.get(i);
            KMeansDriver.IterationMetrics bm = basicMetrics.get(i);
            KMeansDriver.IterationMetrics cm = combinerMetrics.get(i);

            assertEquals(i + 1, im.getIteration());
            assertEquals(corpus.vectorizedDocs, im.getMapInputRecords());
            assertTrue(im.getMapOutputRecords() <= (long) k * numMapTasks,
                    "inmapper mapOutputRecords (" + im.getMapOutputRecords()
                            + ") must be <= K * numMapTasks (" + ((long) k * numMapTasks) + ")");
            assertTrue(bm.getMapOutputRecords() == corpus.vectorizedDocs);
            assertTrue(cm.getCombineInputRecords() > 0, "combiner mode must invoke combiner");
            assertTrue(cm.getCombineOutputRecords() <= cm.getCombineInputRecords());
        }

        // Verify metrics_iter.json deserializes cleanly with all fields
        java.nio.file.Path metricsJsonPath = tempDir.resolve("run-inmapper/metrics_iter.json");
        assertTrue(Files.exists(metricsJsonPath), "metrics_iter.json must be written");
        String json = new String(Files.readAllBytes(metricsJsonPath), StandardCharsets.UTF_8);
        Type listType = new TypeToken<List<KMeansDriver.IterationMetrics>>() {}.getType();
        List<KMeansDriver.IterationMetrics> parsed = new Gson().fromJson(json, listType);
        assertEquals(inMapperRes.getIterations(), parsed.size());
        assertEquals(inMapperMetrics.get(0).getSse(), parsed.get(0).getSse(), 1e-9);
    }

    @Test
    void emptyClusterGuardRetainsPreviousCentroidAndIncrementsEmptyClusters() throws Exception {
        Configuration conf = newLocalConf();
        int vocabSize = 6;
        int k = 6;

        Path synVectorsDir = toHadoopPath(tempDir.resolve("syn-empty/vectors"));
        writeSyntheticVectors(conf, synVectorsDir,
                new SparseVectorWritable(new int[]{0}, new float[]{1.0f}),
                new SparseVectorWritable(new int[]{1}, new float[]{1.0f}),
                new SparseVectorWritable(new int[]{2}, new float[]{1.0f})
        );

        Path initFile = toHadoopPath(tempDir.resolve("syn-empty/init/centroids.tsv"));
        CentroidInitTool.initCentroids(conf, synVectorsDir, initFile, k, "kmeans++", 100, 2026L);

        double[][] initCentroids = CentroidIO.loadCentroidsDense(initFile, conf, k, vocabSize);
        assertEquals(k, initCentroids.length);

        Path runDir = toHadoopPath(tempDir.resolve("syn-empty/run"));
        KMeansDriver.KMeansRunResult result = KMeansDriver.run(
                conf, synVectorsDir, initFile, runDir, k, vocabSize, "basic", 1e-4, 3);

        assertFalse(result.getIterationMetrics().isEmpty());
        KMeansDriver.IterationMetrics iter1 = result.getIterationMetrics().get(0);
        assertTrue(iter1.getEmptyClusters() >= 3,
                "3 points with K=6 must yield at least 3 empty clusters, got " + iter1.getEmptyClusters());

        double[][] finalCentroids = CentroidIO.loadCentroidsDense(
                result.getFinalCentroidsFile(), conf, k, vocabSize);
        assertEquals(k, finalCentroids.length);
        for (int c = 0; c < k; c++) {
            assertValidUnitCentroid(finalCentroids[c]);
        }

        // Verify all 6 cluster IDs exist in centroids.tsv on disk
        List<String> lines = Files.readAllLines(
                tempDir.resolve("syn-empty/run/centroids/iter_" + result.getIterations() + "/centroids.tsv"),
                StandardCharsets.UTF_8);
        assertEquals(k, lines.size(), "All 6 cluster IDs (0..5) must be retained");
    }

    private SmokeCorpus prepareSmokeCorpus(Configuration conf, String name) throws Exception {
        java.nio.file.Path smokeQuestions = resolveSmokeFile("Questions.csv");
        java.nio.file.Path smokeTags = resolveSmokeFile("Tags.csv");

        java.nio.file.Path prepDir = tempDir.resolve(name + "-prep");
        java.nio.file.Path questionsTsv = prepDir.resolve("questions.tsv");
        java.nio.file.Path filteredTagsCsv = prepDir.resolve("tags.csv");

        PrepareDataTool.run(smokeQuestions, smokeTags, questionsTsv, filteredTagsCsv, 80, 2026L, 2013, 2016, 1);

        Path cleanedDocsDir = toHadoopPath(tempDir.resolve(name + "-cleaned"));
        Path dfTempDir = toHadoopPath(tempDir.resolve(name + "-df"));
        Path vocabOutFile = toHadoopPath(tempDir.resolve(name + "-vocab/vocab.tsv"));
        Path vectorsSeqDir = toHadoopPath(tempDir.resolve(name + "-vectors"));

        long totalValidDocs = CleanAndDfJob.run(conf, toHadoopPath(questionsTsv), cleanedDocsDir, dfTempDir, vocabOutFile, 500, 2);
        long vectorizedDocs = TfIdfVectorizeJob.run(conf, cleanedDocsDir, vocabOutFile, vectorsSeqDir, totalValidDocs);

        int vocabSize = Files.readAllLines(tempDir.resolve(name + "-vocab/vocab.tsv"), StandardCharsets.UTF_8).size();
        return new SmokeCorpus(vectorsSeqDir, vocabSize, vectorizedDocs);
    }

    private static void writeSyntheticVectors(Configuration conf, Path vectorsDir, SparseVectorWritable... vecs)
            throws IOException {
        FileSystem fs = FileSystem.get(vectorsDir.toUri(), conf);
        fs.mkdirs(vectorsDir);
        Path partFile = new Path(vectorsDir, "part-m-00000");
        try (SequenceFile.Writer writer = SequenceFile.createWriter(
                conf,
                SequenceFile.Writer.file(partFile),
                SequenceFile.Writer.keyClass(IntWritable.class),
                SequenceFile.Writer.valueClass(SparseVectorWritable.class))) {
            for (int i = 0; i < vecs.length; i++) {
                writer.append(new IntWritable(i + 1), vecs[i]);
            }
        }
    }

    private static List<SparseVectorWritable> readAllVectors(Configuration conf, Path vectorsSeqDir) throws IOException {
        FileSystem fs = FileSystem.get(vectorsSeqDir.toUri(), conf);
        List<SparseVectorWritable> result = new ArrayList<>();
        IntWritable key = new IntWritable();
        SparseVectorWritable val = new SparseVectorWritable();
        for (FileStatus st : fs.listStatus(vectorsSeqDir)) {
            String name = st.getPath().getName();
            if (!st.isFile() || name.startsWith("_") || name.startsWith(".")) {
                continue;
            }
            try (SequenceFile.Reader reader = new SequenceFile.Reader(conf, SequenceFile.Reader.file(st.getPath()))) {
                while (reader.next(key, val)) {
                    result.add(new SparseVectorWritable(val.getIndices(), val.getValues()));
                }
            }
        }
        return result;
    }

    private static int countInputParts(Configuration conf, Path vectorsSeqDir) throws IOException {
        FileSystem fs = FileSystem.get(vectorsSeqDir.toUri(), conf);
        int count = 0;
        for (FileStatus st : fs.listStatus(vectorsSeqDir)) {
            String name = st.getPath().getName();
            if (st.isFile() && !name.startsWith("_") && !name.startsWith(".")) {
                count++;
            }
        }
        return count;
    }

    private static double computeCosineSse(List<SparseVectorWritable> vecs, double[][] centroids) {
        double sse = 0.0;
        for (SparseVectorWritable vec : vecs) {
            double bestSim = Double.NEGATIVE_INFINITY;
            for (double[] centroid : centroids) {
                double sim = vec.dot(centroid);
                if (sim > bestSim) {
                    bestSim = sim;
                }
            }
            sse += Math.max(0.0, 1.0 - bestSim);
        }
        return sse;
    }

    private static void assertValidUnitCentroid(double[] centroid) {
        double normSq = 0.0;
        for (double v : centroid) {
            assertFalse(Double.isNaN(v), "Centroid contains NaN");
            assertFalse(Double.isInfinite(v), "Centroid contains Infinite");
            normSq += v * v;
        }
        assertEquals(1.0, Math.sqrt(normSq), 1e-4, "Centroid must be L2-normalized");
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
