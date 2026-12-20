package com.duckmeans.prep;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Stage 1 data preparation tool.
 *
 * <p>Streams {@code Questions.csv} ({@code ISO-8859-1}, multi-line quoted bodies),
 * filters open questions within {@code [minYear, maxYear]} and {@code score >= minScore},
 * performs single-pass stratified reservoir sampling across years, writes normalized
 * 1-line-per-record UTF-8 TSV ({@code questions.tsv}), and filters {@code Tags.csv}
 * to matching question IDs ({@code tags.csv}).
 */
public final class PrepareDataTool {

    public static final int DEFAULT_SAMPLE_SIZE = 50_000;
    public static final long DEFAULT_SEED = 2026L;
    public static final int DEFAULT_MIN_YEAR = 2013;
    public static final int DEFAULT_MAX_YEAR = 2016;
    public static final int DEFAULT_MIN_SCORE = 1;

    private static final int IO_BUFFER_BYTES = 64 * 1024;
    private static final Pattern CONTROL_WHITESPACE = Pattern.compile("[\\t\\r\\n]+");

    private PrepareDataTool() {
    }

    public static final class PrepStats {
        private final long totalQuestions;
        private final long eligibleQuestions;
        private final int sampledQuestions;
        private final long totalTags;
        private final long writtenTags;
        private final Map<Integer, Integer> sampledPerYear;

        public PrepStats(long totalQuestions,
                         long eligibleQuestions,
                         int sampledQuestions,
                         long totalTags,
                         long writtenTags,
                         Map<Integer, Integer> sampledPerYear) {
            this.totalQuestions = totalQuestions;
            this.eligibleQuestions = eligibleQuestions;
            this.sampledQuestions = sampledQuestions;
            this.totalTags = totalTags;
            this.writtenTags = writtenTags;
            this.sampledPerYear = Collections.unmodifiableMap(new LinkedHashMap<>(sampledPerYear));
        }

        public long getTotalQuestions() {
            return totalQuestions;
        }

        public long getEligibleQuestions() {
            return eligibleQuestions;
        }

        public int getSampledQuestions() {
            return sampledQuestions;
        }

        public long getTotalTags() {
            return totalTags;
        }

        public long getWrittenTags() {
            return writtenTags;
        }

        public Map<Integer, Integer> getSampledPerYear() {
            return sampledPerYear;
        }

        @Override
        public String toString() {
            return "PrepStats{"
                    + "totalQuestions=" + totalQuestions
                    + ", eligibleQuestions=" + eligibleQuestions
                    + ", sampledQuestions=" + sampledQuestions
                    + ", totalTags=" + totalTags
                    + ", writtenTags=" + writtenTags
                    + ", sampledPerYear=" + sampledPerYear
                    + '}';
        }
    }

    private static final class QuestionRecord {
        private final long id;
        private final int year;
        private final int score;
        private final String title;
        private final String body;

        QuestionRecord(long id, int year, int score, String title, String body) {
            this.id = id;
            this.year = year;
            this.score = score;
            this.title = title;
            this.body = body;
        }

        long getId() {
            return id;
        }
    }

    /**
     * Executes data preparation, writing {@code outQuestionsTsv} (headerless UTF-8 TSV)
     * and {@code outTagsCsv} (UTF-8 CSV with {@code Id,Tag} header).
     */
    public static PrepStats run(Path questionsCsv,
                                Path tagsCsv,
                                Path outQuestionsTsv,
                                Path outTagsCsv,
                                int sampleSize,
                                long seed,
                                int minYear,
                                int maxYear,
                                int minScore) throws IOException {
        Objects.requireNonNull(questionsCsv, "questionsCsv must not be null");
        Objects.requireNonNull(tagsCsv, "tagsCsv must not be null");
        Objects.requireNonNull(outQuestionsTsv, "outQuestionsTsv must not be null");
        Objects.requireNonNull(outTagsCsv, "outTagsCsv must not be null");
        if (minYear > maxYear) {
            throw new IllegalArgumentException("minYear (" + minYear + ") > maxYear (" + maxYear + ")");
        }
        if (sampleSize < 0) {
            throw new IllegalArgumentException("sampleSize must be >= 0, got " + sampleSize);
        }

        int numYears = maxYear - minYear + 1;
        int perYearCap = sampleSize / numYears;
        List<List<QuestionRecord>> reservoirs = new ArrayList<>(numYears);
        for (int i = 0; i < numYears; i++) {
            reservoirs.add(new ArrayList<>(Math.min(perYearCap, 16_384)));
        }
        long[] seenPerYear = new long[numYears];
        Random random = new Random(seed);

        long totalQuestions = 0L;
        long eligibleQuestions = 0L;

        CSVFormat inputCsvFormat = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .build();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(Files.newInputStream(questionsCsv), StandardCharsets.ISO_8859_1),
                IO_BUFFER_BYTES);
             CSVParser parser = inputCsvFormat.parse(reader)) {

            for (CSVRecord record : parser) {
                totalQuestions++;

                if (!isOpenQuestion(getColumn(record, "ClosedDate"))) {
                    continue;
                }

                Integer year = parseYear(getColumn(record, "CreationDate"));
                if (year == null || year < minYear || year > maxYear) {
                    continue;
                }

                Integer score = parseInteger(getColumn(record, "Score"));
                if (score == null || score < minScore) {
                    continue;
                }

                Long id = parseLong(getColumn(record, "Id"));
                if (id == null) {
                    continue;
                }

                eligibleQuestions++;
                if (perYearCap <= 0) {
                    continue;
                }

                int bucket = year - minYear;
                long seen = ++seenPerYear[bucket];
                List<QuestionRecord> reservoir = reservoirs.get(bucket);

                if (reservoir.size() < perYearCap) {
                    reservoir.add(toQuestionRecord(record, id, year, score));
                } else {
                    long swapIndex = nextLong(random, seen);
                    if (swapIndex < perYearCap) {
                        reservoir.set((int) swapIndex, toQuestionRecord(record, id, year, score));
                    }
                }
            }
        }

        int totalSampled = 0;
        for (int i = 0; i < numYears; i++) {
            totalSampled += reservoirs.get(i).size();
        }
        List<QuestionRecord> sampled = new ArrayList<>(totalSampled);
        Map<Integer, Integer> sampledPerYear = new LinkedHashMap<>();
        for (int i = 0; i < numYears; i++) {
            List<QuestionRecord> bucketRecords = reservoirs.get(i);
            sampledPerYear.put(minYear + i, bucketRecords.size());
            sampled.addAll(bucketRecords);
        }
        sampled.sort(Comparator.comparingLong(QuestionRecord::getId));

        Set<Long> sampledIds = new HashSet<>(Math.max(16, sampled.size() * 2));
        createParentDirectories(outQuestionsTsv);
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(Files.newOutputStream(outQuestionsTsv), StandardCharsets.UTF_8),
                IO_BUFFER_BYTES)) {
            for (QuestionRecord q : sampled) {
                sampledIds.add(q.id);
                writer.write(Long.toString(q.id));
                writer.write('\t');
                writer.write(Integer.toString(q.year));
                writer.write('\t');
                writer.write(Integer.toString(q.score));
                writer.write('\t');
                writer.write(q.title);
                writer.write('\t');
                writer.write(q.body);
                writer.write('\n');
            }
        }

        long totalTags = 0L;
        long writtenTags = 0L;
        createParentDirectories(outTagsCsv);

        CSVFormat outputTagsFormat = CSVFormat.DEFAULT.builder()
                .setHeader("Id", "Tag")
                .setRecordSeparator('\n')
                .build();

        try (BufferedReader tagReader = new BufferedReader(
                new InputStreamReader(Files.newInputStream(tagsCsv), StandardCharsets.ISO_8859_1),
                IO_BUFFER_BYTES);
             CSVParser tagParser = inputCsvFormat.parse(tagReader);
             BufferedWriter tagWriter = new BufferedWriter(
                     new OutputStreamWriter(Files.newOutputStream(outTagsCsv), StandardCharsets.UTF_8),
                     IO_BUFFER_BYTES);
             CSVPrinter tagPrinter = new CSVPrinter(tagWriter, outputTagsFormat)) {

            for (CSVRecord record : tagParser) {
                totalTags++;
                Long id = parseLong(getColumn(record, "Id"));
                String tag = getColumn(record, "Tag");
                if (id != null && tag != null && sampledIds.contains(id)) {
                    tagPrinter.printRecord(Long.toString(id), tag);
                    writtenTags++;
                }
            }
        }

        return new PrepStats(
                totalQuestions,
                eligibleQuestions,
                sampled.size(),
                totalTags,
                writtenTags,
                sampledPerYear
        );
    }

    public static void main(String[] args) throws Exception {
        Path questionsCsv = null;
        Path tagsCsv = null;
        Path outDir = null;
        int sampleSize = DEFAULT_SAMPLE_SIZE;
        long seed = DEFAULT_SEED;
        int minYear = DEFAULT_MIN_YEAR;
        int maxYear = DEFAULT_MAX_YEAR;
        int minScore = DEFAULT_MIN_SCORE;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--questions":
                    questionsCsv = Paths.get(requireArgValue(args, ++i, arg));
                    break;
                case "--tags":
                    tagsCsv = Paths.get(requireArgValue(args, ++i, arg));
                    break;
                case "--out-dir":
                    outDir = Paths.get(requireArgValue(args, ++i, arg));
                    break;
                case "--sample-size":
                    sampleSize = Integer.parseInt(requireArgValue(args, ++i, arg));
                    break;
                case "--seed":
                    seed = Long.parseLong(requireArgValue(args, ++i, arg));
                    break;
                case "--min-year":
                    minYear = Integer.parseInt(requireArgValue(args, ++i, arg));
                    break;
                case "--max-year":
                    maxYear = Integer.parseInt(requireArgValue(args, ++i, arg));
                    break;
                case "--min-score":
                    minScore = Integer.parseInt(requireArgValue(args, ++i, arg));
                    break;
                default:
                    throw new IllegalArgumentException("Unknown argument: " + arg);
            }
        }

        if (questionsCsv == null || tagsCsv == null || outDir == null) {
            throw new IllegalArgumentException(
                    "Required arguments: --questions <path> --tags <path> --out-dir <dir>");
        }

        Path outQuestionsTsv = outDir.resolve("questions.tsv");
        Path outTagsCsv = outDir.resolve("tags.csv");

        PrepStats stats = run(
                questionsCsv, tagsCsv, outQuestionsTsv, outTagsCsv,
                sampleSize, seed, minYear, maxYear, minScore
        );
        System.out.println("PrepareDataTool completed: " + stats);
    }

    private static String requireArgValue(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
        return args[index];
    }

    private static QuestionRecord toQuestionRecord(CSVRecord record, long id, int year, int score) {
        String title = sanitizeTsvField(getColumn(record, "Title"));
        String body = sanitizeTsvField(getColumn(record, "Body"));
        return new QuestionRecord(id, year, score, title, body);
    }

    private static String getColumn(CSVRecord record, String column) {
        return record.isSet(column) ? record.get(column) : null;
    }

    private static String sanitizeTsvField(String value) {
        if (value == null) {
            return "";
        }
        return CONTROL_WHITESPACE.matcher(value).replaceAll(" ");
    }

    private static boolean isOpenQuestion(String closedDate) {
        if (closedDate == null) {
            return true;
        }
        String trimmed = closedDate.trim();
        return trimmed.isEmpty() || "NA".equalsIgnoreCase(trimmed);
    }

    private static Integer parseYear(String creationDate) {
        if (creationDate == null) {
            return null;
        }
        String trimmed = creationDate.trim();
        if (trimmed.length() < 4) {
            return null;
        }
        return parseInteger(trimmed.substring(0, 4));
    }

    private static Integer parseInteger(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Long parseLong(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(trimmed);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static long nextLong(Random random, long bound) {
        if (bound <= Integer.MAX_VALUE) {
            return random.nextInt((int) bound);
        }
        long bits;
        long val;
        do {
            bits = random.nextLong() & Long.MAX_VALUE;
            val = bits % bound;
        } while (bits - val + (bound - 1L) < 0L);
        return val;
    }

    private static void createParentDirectories(Path filePath) throws IOException {
        Path parent = filePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
    }
}
