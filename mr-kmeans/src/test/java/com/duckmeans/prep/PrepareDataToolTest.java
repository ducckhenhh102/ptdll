package com.duckmeans.prep;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrepareDataToolTest {

    @TempDir
    Path tempDir;

    @Test
    void normalizesMultilineBodyTabsAndIso88591ToSingleLineUtf8Tsv() throws Exception {
        Path questionsCsv = tempDir.resolve("Questions.csv");
        Path tagsCsv = tempDir.resolve("Tags.csv");
        Path outTsv = tempDir.resolve("out/questions.tsv");
        Path outTags = tempDir.resolve("out/tags.csv");

        String csv = "Id,OwnerUserId,CreationDate,ClosedDate,Score,Title,Body\n"
                + "101,10,2014-05-01T12:00:00Z,NA,5,\"Café\tTitle\nLine2\",\"<p>Price is £10.\nSecond\tline\r\nThird line</p>\"\n";
        writeIso88591(questionsCsv, csv);
        writeIso88591(tagsCsv, "Id,Tag\n101,java\n");

        PrepareDataTool.PrepStats stats = PrepareDataTool.run(
                questionsCsv, tagsCsv, outTsv, outTags,
                4, 2026L, 2013, 2016, 1
        );

        List<String> lines = Files.readAllLines(outTsv, StandardCharsets.UTF_8);
        assertEquals(1, lines.size(), "Expected 1 TSV line without header row");
        String[] cols = lines.get(0).split("\t", -1);
        assertEquals(5, cols.length, "Expected 5 tab-separated columns");
        assertEquals("101", cols[0]);
        assertEquals("2014", cols[1]);
        assertEquals("5", cols[2]);
        assertEquals("Café Title Line2", cols[3]);
        assertEquals("<p>Price is £10. Second line Third line</p>", cols[4]);
        assertEquals(1, stats.getSampledQuestions());
    }

    @Test
    void excludesClosedLowScoreAndOutOfRangeYears() throws Exception {
        Path questionsCsv = tempDir.resolve("Questions.csv");
        Path tagsCsv = tempDir.resolve("Tags.csv");
        Path outTsv = tempDir.resolve("questions.tsv");
        Path outTags = tempDir.resolve("tags.csv");

        String csv = "Id,OwnerUserId,CreationDate,ClosedDate,Score,Title,Body\n"
                + "1,10,2012-12-31T23:59:59Z,NA,10,TooEarly,Body\n"
                + "2,10,2017-01-01T00:00:00Z,NA,10,TooLate,Body\n"
                + "3,10,2014-06-01T00:00:00Z,2014-06-02T00:00:00Z,10,Closed,Body\n"
                + "4,10,2014-06-01T00:00:00Z,NA,0,ZeroScore,Body\n"
                + "5,10,2014-06-01T00:00:00Z,NA,-3,NegativeScore,Body\n"
                + "6,10,2013-01-01T00:00:00Z,NA,1,Valid2013,Body\n"
                + "7,10,2016-12-31T00:00:00Z,,2,Valid2016EmptyClosedDate,Body\n";
        writeIso88591(questionsCsv, csv);
        writeIso88591(tagsCsv, "Id,Tag\n");

        PrepareDataTool.PrepStats stats = PrepareDataTool.run(
                questionsCsv, tagsCsv, outTsv, outTags,
                40, 2026L, 2013, 2016, 1
        );

        List<String> lines = Files.readAllLines(outTsv, StandardCharsets.UTF_8);
        assertEquals(2, lines.size());
        assertEquals("6", lines.get(0).split("\t")[0]);
        assertEquals("7", lines.get(1).split("\t")[0]);
        assertEquals(2, stats.getEligibleQuestions());
        assertEquals(2, stats.getSampledQuestions());
    }

    @Test
    void stratifiedSamplingProducesExactPerYearCountsAndIsDeterministic() throws Exception {
        Path questionsCsv = tempDir.resolve("Questions.csv");
        Path tagsCsv = tempDir.resolve("Tags.csv");
        Path outTsv1 = tempDir.resolve("run1/questions.tsv");
        Path outTags1 = tempDir.resolve("run1/tags.csv");
        Path outTsv2 = tempDir.resolve("run2/questions.tsv");
        Path outTags2 = tempDir.resolve("run2/tags.csv");

        StringBuilder sb = new StringBuilder("Id,OwnerUserId,CreationDate,ClosedDate,Score,Title,Body\n");
        long id = 1000;
        for (int year = 2013; year <= 2016; year++) {
            for (int i = 0; i < 10; i++) {
                id++;
                sb.append(id).append(",1,").append(year).append("-03-15T10:00:00Z,NA,5,Title ")
                        .append(id).append(",Body ").append(id).append("\n");
            }
        }
        writeIso88591(questionsCsv, sb.toString());
        writeIso88591(tagsCsv, "Id,Tag\n");

        PrepareDataTool.run(questionsCsv, tagsCsv, outTsv1, outTags1, 8, 2026L, 2013, 2016, 1);
        PrepareDataTool.run(questionsCsv, tagsCsv, outTsv2, outTags2, 8, 2026L, 2013, 2016, 1);

        List<String> lines1 = Files.readAllLines(outTsv1, StandardCharsets.UTF_8);
        List<String> lines2 = Files.readAllLines(outTsv2, StandardCharsets.UTF_8);

        assertEquals(8, lines1.size());
        assertEquals(lines1, lines2, "Stratified sampling with same seed must be deterministic");

        Map<String, Integer> yearCounts = new HashMap<>();
        long prevId = -1;
        for (String line : lines1) {
            String[] cols = line.split("\t", -1);
            long qid = Long.parseLong(cols[0]);
            assertTrue(qid > prevId, "Output must be sorted by id ascending");
            prevId = qid;
            yearCounts.merge(cols[1], 1, Integer::sum);
        }
        assertEquals(2, yearCounts.get("2013"));
        assertEquals(2, yearCounts.get("2014"));
        assertEquals(2, yearCounts.get("2015"));
        assertEquals(2, yearCounts.get("2016"));
    }

    @Test
    void filtersTagsToSampledQuestionIdsOnly() throws Exception {
        Path questionsCsv = tempDir.resolve("Questions.csv");
        Path tagsCsv = tempDir.resolve("Tags.csv");
        Path outTsv = tempDir.resolve("questions.tsv");
        Path outTags = tempDir.resolve("tags.csv");

        StringBuilder qSb = new StringBuilder("Id,OwnerUserId,CreationDate,ClosedDate,Score,Title,Body\n");
        // 1 closed question (id 10), 1 low-score question (id 20), plus 5 eligible questions in 2015 (ids 100..104)
        qSb.append("10,1,2015-01-01T00:00:00Z,2015-01-02T00:00:00Z,5,Closed,Body\n");
        qSb.append("20,1,2015-01-01T00:00:00Z,NA,0,LowScore,Body\n");
        for (int id = 100; id < 105; id++) {
            qSb.append(id).append(",1,2015-05-01T00:00:00Z,NA,5,Title ").append(id).append(",Body\n");
        }
        writeIso88591(questionsCsv, qSb.toString());

        StringBuilder tSb = new StringBuilder("Id,Tag\n");
        tSb.append("10,closed-tag\n");
        tSb.append("20,lowscore-tag\n");
        tSb.append("999,missing-question-tag\n");
        for (int id = 100; id < 105; id++) {
            tSb.append(id).append(",java\n");
            tSb.append(id).append(",hadoop\n");
        }
        writeIso88591(tagsCsv, tSb.toString());

        // sampleSize = 8 across 4 years => 2 per year (so 2 of the 5 questions in 2015)
        PrepareDataTool.run(questionsCsv, tagsCsv, outTsv, outTags, 8, 2026L, 2013, 2016, 1);

        Set<Long> sampledIds = new HashSet<>();
        for (String line : Files.readAllLines(outTsv, StandardCharsets.UTF_8)) {
            sampledIds.add(Long.parseLong(line.split("\t")[0]));
        }
        assertEquals(2, sampledIds.size());

        List<String> rawTagLines = Files.readAllLines(outTags, StandardCharsets.UTF_8);
        assertFalse(rawTagLines.isEmpty());
        assertEquals("Id,Tag", rawTagLines.get(0), "tags.csv must preserve Id,Tag header");

        Set<Long> tagIds = new HashSet<>();
        int tagRows = 0;
        try (CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build()
                .parse(Files.newBufferedReader(outTags, StandardCharsets.UTF_8))) {
            for (CSVRecord rec : parser) {
                long qid = Long.parseLong(rec.get("Id"));
                assertTrue(sampledIds.contains(qid), "Unexpected tag for unsampled/excluded Id: " + qid);
                tagIds.add(qid);
                tagRows++;
            }
        }
        assertEquals(sampledIds, tagIds);
        assertEquals(4, tagRows);
    }

    @Test
    void mainCliWritesQuestionsTsvAndTagsCsvInOutDir() throws Exception {
        Path questionsCsv = tempDir.resolve("Questions.csv");
        Path tagsCsv = tempDir.resolve("Tags.csv");
        Path outDir = tempDir.resolve("cli-out");

        writeIso88591(questionsCsv,
                "Id,OwnerUserId,CreationDate,ClosedDate,Score,Title,Body\n"
                        + "42,1,2013-07-01T00:00:00Z,NA,3,CLI Title,CLI Body\n");
        writeIso88591(tagsCsv, "Id,Tag\n42,java\n");

        PrepareDataTool.main(new String[]{
                "--questions", questionsCsv.toString(),
                "--tags", tagsCsv.toString(),
                "--out-dir", outDir.toString(),
                "--sample-size", "4",
                "--seed", "2026"
        });

        Path outTsv = outDir.resolve("questions.tsv");
        Path outTags = outDir.resolve("tags.csv");
        assertTrue(Files.exists(outTsv));
        assertTrue(Files.exists(outTags));

        List<String> tsvLines = Files.readAllLines(outTsv, StandardCharsets.UTF_8);
        assertEquals(1, tsvLines.size());
        assertEquals("42\t2013\t3\tCLI Title\tCLI Body", tsvLines.get(0));

        List<String> tagLines = Files.readAllLines(outTags, StandardCharsets.UTF_8);
        assertEquals(2, tagLines.size());
        assertEquals("Id,Tag", tagLines.get(0));
        assertEquals("42,java", tagLines.get(1));
    }

    private static void writeIso88591(Path path, String content) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.ISO_8859_1)) {
            writer.write(content);
        }
    }
}
