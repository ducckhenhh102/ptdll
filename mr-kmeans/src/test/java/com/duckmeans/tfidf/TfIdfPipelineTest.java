package com.duckmeans.tfidf;

import com.duckmeans.model.SparseVectorWritable;
import com.duckmeans.prep.PrepareDataTool;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TfIdfPipelineTest {

    @TempDir
    java.nio.file.Path tempDir;

    @Test
    void runsEndToEndLocalMapReduceTfIdfOnSmokeSample() throws Exception {
        java.nio.file.Path smokeQuestions = resolveSmokeFile("Questions.csv");
        java.nio.file.Path smokeTags = resolveSmokeFile("Tags.csv");

        java.nio.file.Path prepDir = tempDir.resolve("prep");
        java.nio.file.Path questionsTsv = prepDir.resolve("questions.tsv");
        java.nio.file.Path filteredTagsCsv = prepDir.resolve("tags.csv");

        PrepareDataTool.PrepStats prepStats = PrepareDataTool.run(
                smokeQuestions,
                smokeTags,
                questionsTsv,
                filteredTagsCsv,
                80,
                2026L,
                2013,
                2016,
                1
        );
        assertEquals(80, prepStats.getSampledQuestions(), "Smoke fixture should yield 80 sampled questions");

        Configuration conf = newLocalConf();
        Path inputTsvPath = toHadoopPath(questionsTsv);
        Path cleanedDocsDir = toHadoopPath(tempDir.resolve("cleaned-docs"));
        Path dfTempDir = toHadoopPath(tempDir.resolve("df-temp"));
        Path vocabOutFile = toHadoopPath(tempDir.resolve("vocab/vocab.tsv"));
        Path vectorsSeqDir = toHadoopPath(tempDir.resolve("vectors-seq"));

        int vocabLimit = 500;
        int minDf = 2;
        long totalValidDocs = CleanAndDfJob.run(
                conf,
                inputTsvPath,
                cleanedDocsDir,
                dfTempDir,
                vocabOutFile,
                vocabLimit,
                minDf
        );

        assertTrue(totalValidDocs > 0 && totalValidDocs <= 80,
                "Expected valid docs in (0, 80], got " + totalValidDocs);

        List<String> vocabLines = Files.readAllLines(
                tempDir.resolve("vocab/vocab.tsv"),
                StandardCharsets.UTF_8
        );
        assertFalse(vocabLines.isEmpty(), "vocab.tsv must not be empty");
        assertTrue(vocabLines.size() <= vocabLimit,
                "vocab.tsv size " + vocabLines.size() + " exceeds limit " + vocabLimit);

        int maxAllowedDf = (int) (0.5 * totalValidDocs);
        for (int expectedId = 0; expectedId < vocabLines.size(); expectedId++) {
            String[] cols = vocabLines.get(expectedId).split("\t", -1);
            assertEquals(4, cols.length, "Expected 4 columns in vocab.tsv: term, termId, df, idf");
            String term = cols[0];
            int termId = Integer.parseInt(cols[1]);
            int df = Integer.parseInt(cols[2]);
            double idf = Double.parseDouble(cols[3]);

            assertFalse(term.isEmpty(), "Term must not be empty");
            assertEquals(expectedId, termId, "termId must be sequential 0..V-1");
            assertTrue(df >= minDf, "DF below minDf for term " + term + ": " + df);
            assertTrue(df <= maxAllowedDf, "DF above 0.5*N for term " + term + ": " + df);
            double expectedIdf = Math.log((totalValidDocs + 1.0) / (df + 1.0));
            assertEquals(expectedIdf, idf, 1e-6, "IDF mismatch for term " + term);
        }

        long vectorizedDocs = TfIdfVectorizeJob.run(
                conf,
                cleanedDocsDir,
                vocabOutFile,
                vectorsSeqDir,
                totalValidDocs
        );
        assertTrue(vectorizedDocs > 0 && vectorizedDocs <= totalValidDocs,
                "Expected vectorizedDocs in (0, totalValidDocs], got " + vectorizedDocs);

        List<SparseVectorWritable> vectors = readSequenceVectors(conf, vectorsSeqDir, vocabLines.size());
        assertEquals(vectorizedDocs, vectors.size(),
                "SequenceFile vector count must match vectorizedDocs counter");
        for (SparseVectorWritable vec : vectors) {
            assertTrue(vec.getIndices().length > 0, "Zero-length vector must be skipped");
            assertTrue(Math.abs(vec.norm2() - 1.0) < 1e-4,
                    "Vector must be L2-normalized, got norm2=" + vec.norm2());
        }
    }

    @Test
    void balancesUnigramsAndBigramsRecognizesSpecialTermsAndSkipsZeroMatchDocs() throws Exception {
        java.nio.file.Path inputTsv = tempDir.resolve("synthetic.tsv");
        StringBuilder tsv = new StringBuilder();
        // Docs 1..6 share C++ (.NET) and memory/allocator terms so DF filtering and special unigrams trigger.
        for (int id = 1; id <= 6; id++) {
            tsv.append(id).append("\t2015\t5\t")
                    .append("C++ memory allocator pool\t")
                    .append("Using C++ pointer vector template cache buffer stream ")
                    .append("and .NET runtime assembly thread task async.\n");
        }
        // Docs 7..9 have different terms (python, django, queryset) repeated so they meet minDf=2.
        for (int id = 7; id <= 9; id++) {
            tsv.append(id).append("\t2015\t4\t")
                    .append("Python Django queryset optimization\t")
                    .append("Database migration index select prefetch related model.\n");
        }
        // Doc 10 has >= 5 valid tokens, all completely unique across corpus (DF=1), so after minDf=2
        // it matches 0 vocab terms and must be skipped by TfIdfVectorizeJob.
        tsv.append("10\t2015\t2\t")
                .append("Uniquealpha Uniquebeta Uniquegamma\t")
                .append("Uniquedelta Uniqueepsilon Uniquezeta Uniqueeta.\n");
        // Doc 11 has < 5 valid tokens so CleanAndDfJob skips it completely.
        tsv.append("11\t2015\t2\tJava\tSpring help please.\n");

        try (BufferedWriter writer = Files.newBufferedWriter(inputTsv, StandardCharsets.UTF_8)) {
            writer.write(tsv.toString());
        }

        Configuration conf = newLocalConf();
        Path cleanedDocsDir = toHadoopPath(tempDir.resolve("syn-cleaned"));
        Path dfTempDir = toHadoopPath(tempDir.resolve("syn-df"));
        Path vocabFile = toHadoopPath(tempDir.resolve("syn-vocab.tsv"));
        Path vectorsDir = toHadoopPath(tempDir.resolve("syn-vectors"));

        // 10 valid docs (doc 11 skipped); maxAllowedDf = (int)(0.5 * 10) = 5 -> docs 1..6 (df=6) filtered out,
        // docs 7..9 (df=3) kept! Wait: let's also add docs 12..14 with general words so C++ has df=5 <= 0.5*13=6!
        // Rewrite with 3 extra docs (total 13 valid docs -> 0.5*13 = 6 -> df=6 passes!).
        tsv.append("12\t2015\t3\tDocker container network bridge\tKubernetes pod service ingress deployment.\n");
        tsv.append("13\t2015\t3\tGradle maven dependency plugin\tCompiler artifact repository build task.\n");
        tsv.append("14\t2015\t3\tPostgres vacuum analyze planner\tReplication wal checkpoint buffer.\n");
        try (BufferedWriter writer = Files.newBufferedWriter(inputTsv, StandardCharsets.UTF_8)) {
            writer.write(tsv.toString());
        }

        long totalValidDocs = CleanAndDfJob.run(
                conf,
                toHadoopPath(inputTsv),
                cleanedDocsDir,
                dfTempDir,
                vocabFile,
                28,
                2
        );
        // Docs 1..10 and 12..14 => 13 valid docs (doc 11 skipped)
        assertEquals(13L, totalValidDocs);

        List<String> vocabLines = Files.readAllLines(tempDir.resolve("syn-vocab.tsv"), StandardCharsets.UTF_8);
        assertEquals(28, vocabLines.size(), "Vocab should fill up to vocabLimit=28");

        Set<String> terms = new HashSet<>();
        Map<String, Integer> termIds = new HashMap<>();
        Map<String, Double> idfs = new HashMap<>();
        int unigramCount = 0;
        int bigramCount = 0;
        for (String line : vocabLines) {
            String[] cols = line.split("\t", -1);
            String term = cols[0];
            terms.add(term);
            termIds.put(term, Integer.parseInt(cols[1]));
            idfs.put(term, Double.parseDouble(cols[3]));
            if (isUnigramForTest(term)) {
                unigramCount++;
            } else {
                bigramCount++;
            }
        }

        assertTrue(terms.contains("cpp_lang"), "Special unigram cpp_lang should be in top vocab");
        assertTrue(terms.contains("dotnet_fw"), "Special unigram dotnet_fw should be in top vocab");
        assertTrue(unigramCount <= 21, "Unigrams must be capped at 75% of 28 (=21), got " + unigramCount);
        assertTrue(bigramCount >= 7, "Bigrams should receive remaining slots (>=7), got " + bigramCount);

        long vectorizedDocs = TfIdfVectorizeJob.run(conf, cleanedDocsDir, vocabFile, vectorsDir, totalValidDocs);
        // Doc 10 matches 0 vocab terms, docs 12..14 match 0 vocab terms (DF=1 each), so only docs 1..9 (=9) survive.
        assertEquals(9L, vectorizedDocs, "Only docs with >= 1 vocab match should be vectorized");

        List<SparseVectorWritable> vectors = readSequenceVectors(conf, vectorsDir, vocabLines.size());
        assertEquals(9, vectors.size());
        for (SparseVectorWritable vec : vectors) {
            assertTrue(vec.getIndices().length > 0);
            assertEquals(1.0, vec.norm2(), 1e-4);
        }

        // Verify cleanedDocsDir contains only cleaned doc lines and no DF output leaked
        FileSystem fs = FileSystem.get(cleanedDocsDir.toUri(), conf);
        for (FileStatus st : fs.listStatus(cleanedDocsDir)) {
            if (st.isFile() && !st.getPath().getName().startsWith("_")) {
                assertTrue(st.getPath().getName().startsWith("docs-"),
                        "Unexpected file in cleanedDocsDir: " + st.getPath().getName());
            }
        }
    }

    private static boolean isUnigramForTest(String term) {
        if (!term.contains("_")) {
            return true;
        }
        return "cpp_lang".equals(term)
                || "csharp_lang".equals(term)
                || "fsharp_lang".equals(term)
                || "dotnet_fw".equals(term)
                || "aspnet_fw".equals(term)
                || "nodejs_rt".equals(term)
                || "reactjs_fw".equals(term)
                || "angularjs_fw".equals(term)
                || "vuejs_fw".equals(term)
                || "objectivec_lang".equals(term)
                || "plsql_lang".equals(term)
                || "tsql_lang".equals(term)
                || "utf8_enc".equals(term)
                || "tcpip_net".equals(term);
    }

    private static List<SparseVectorWritable> readSequenceVectors(Configuration conf,
                                                                    Path vectorsSeqDir,
                                                                    int vocabSize) throws IOException {
        FileSystem fs = FileSystem.get(vectorsSeqDir.toUri(), conf);
        FileStatus[] statuses = fs.listStatus(vectorsSeqDir);
        List<SparseVectorWritable> vectors = new ArrayList<>();
        IntWritable key = new IntWritable();
        SparseVectorWritable value = new SparseVectorWritable();

        for (FileStatus status : statuses) {
            String name = status.getPath().getName();
            if (!status.isFile() || name.startsWith("_") || name.startsWith(".")) {
                continue;
            }
            try (SequenceFile.Reader reader = new SequenceFile.Reader(
                    conf, SequenceFile.Reader.file(status.getPath()))) {
                while (reader.next(key, value)) {
                    int[] indices = value.getIndices();
                    float[] vals = value.getValues();
                    for (int i = 0; i < indices.length; i++) {
                        assertTrue(indices[i] >= 0 && indices[i] < vocabSize,
                                "Term index out of bounds: " + indices[i]);
                        if (i > 0) {
                            assertTrue(indices[i] > indices[i - 1], "Indices must be strictly ascending");
                        }
                        assertFalse(Float.isNaN(vals[i]), "Vector value must not be NaN");
                        assertFalse(Float.isInfinite(vals[i]), "Vector value must not be Infinite");
                    }
                    vectors.add(new SparseVectorWritable(indices, vals));
                }
            }
        }
        return vectors;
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
