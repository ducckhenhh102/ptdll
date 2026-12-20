package com.duckmeans.tfidf;

import com.duckmeans.text.TextPreprocessor;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.FileUtil;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.NullWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.input.TextInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.mapreduce.lib.output.MultipleOutputs;
import org.apache.hadoop.mapreduce.lib.output.TextOutputFormat;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Stage 2a MapReduce job: preprocesses {@code questions.tsv}, writes cleaned
 * {@code docId\tterm1:tf1,term2:tf2,...} lines into {@code cleanedDocsDir} via
 * {@link MultipleOutputs}, aggregates document frequencies (DF) into {@code dfTempDir},
 * and selects a balanced unigram/bigram vocabulary with IDF weights into {@code vocabOutFile}.
 */
public final class CleanAndDfJob {

    // Ngưỡng lọc từ điển TF-IDF: loại bỏ từ quá phổ biến xuất hiện ở >50% tổng số câu (MAX_DF_RATIO),
    // và phân bổ 75% từ điển cho Unigram (từ đơn) + 25% cho Bigram (cụm 2 từ liên tiếp).
    public static final String DOCS_OUTPUT_NAME = "docs";
    public static final double MAX_DF_RATIO = 0.5;
    public static final double UNIGRAM_QUOTA_RATIO = 0.75;

    // Áp dụng In-Mapper Combining ngay cả ở bước đếm DF: gom DF cục bộ trong RAM, chỉ flush khi vượt 200.000 từ.
    private static final int IN_MAPPER_DF_FLUSH_LIMIT = 200_000;

    private static final Set<String> SPECIAL_UNIGRAMS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "aspnet_fw",
            "dotnet_fw",
            "objectivec_lang",
            "angularjs_fw",
            "reactjs_fw",
            "nodejs_rt",
            "vuejs_fw",
            "plsql_lang",
            "tsql_lang",
            "tcpip_net",
            "utf8_enc",
            "cpp_lang",
            "csharp_lang",
            "fsharp_lang"
    )));

    public enum Counters {
        VALID_DOCS,
        SKIPPED_SHORT_DOCS,
        MALFORMED_DOCS
    }

    private CleanAndDfJob() {
    }

    public static final class CleanAndDfMapper extends Mapper<LongWritable, Text, Text, IntWritable> {

        private MultipleOutputs<Text, IntWritable> multipleOutputs;
        private final Map<String, Integer> localDf = new HashMap<>();
        private final Text outDocLine = new Text();
        private final Text outTerm = new Text();
        private final IntWritable outDf = new IntWritable();
        private final StringBuilder lineBuilder = new StringBuilder(512);

        @Override
        protected void setup(Context context) {
            multipleOutputs = new MultipleOutputs<>(context);
        }

        @Override
        protected void map(LongWritable key, Text value, Context context)
                throws IOException, InterruptedException {
            String line = value.toString();
            if (line.isEmpty()) {
                return;
            }
            String[] cols = line.split("\t", -1);
            if (cols.length < 5) {
                context.getCounter(Counters.MALFORMED_DOCS).increment(1L);
                return;
            }

            String docIdStr = cols[0].trim();
            try {
                Integer.parseInt(docIdStr);
            } catch (NumberFormatException ex) {
                context.getCounter(Counters.MALFORMED_DOCS).increment(1L);
                return;
            }

            // Gọi TextPreprocessor tách từ (Title x2 + Body <= 200 token); bỏ qua câu quá ngắn/rỗng.
            Map<String, Integer> tfMap = TextPreprocessor.extractTermFrequencies(cols[3], cols[4]);
            if (tfMap.isEmpty()) {
                context.getCounter(Counters.SKIPPED_SHORT_DOCS).increment(1L);
                return;
            }

            context.getCounter(Counters.VALID_DOCS).increment(1L);

            // Ghi dòng tài liệu đã làm sạch (docId\tterm:tf,...) ra nhánh MultipleOutputs "docs"
            // đồng thời tăng bộ đếm DF cục bộ (mỗi từ xuất hiện trong tài liệu này được +1 DF).
            lineBuilder.setLength(0);
            lineBuilder.append(docIdStr).append('\t');
            boolean first = true;
            for (Map.Entry<String, Integer> entry : tfMap.entrySet()) {
                String term = entry.getKey();
                if (!first) {
                    lineBuilder.append(',');
                }
                lineBuilder.append(term).append(':').append(entry.getValue());
                first = false;
                localDf.merge(term, 1, Integer::sum);
            }
            outDocLine.set(lineBuilder.toString());
            multipleOutputs.write(DOCS_OUTPUT_NAME, NullWritable.get(), outDocLine);

            if (localDf.size() >= IN_MAPPER_DF_FLUSH_LIMIT) {
                flushLocalDf(context);
            }
        }

        @Override
        protected void cleanup(Context context) throws IOException, InterruptedException {
            try {
                flushLocalDf(context);
            } finally {
                if (multipleOutputs != null) {
                    multipleOutputs.close();
                }
            }
        }

        private void flushLocalDf(Context context) throws IOException, InterruptedException {
            for (Map.Entry<String, Integer> entry : localDf.entrySet()) {
                outTerm.set(entry.getKey());
                outDf.set(entry.getValue());
                context.write(outTerm, outDf);
            }
            localDf.clear();
        }
    }

    public static final class DfSumReducer extends Reducer<Text, IntWritable, Text, IntWritable> {

        private final IntWritable sumOut = new IntWritable();

        @Override
        protected void reduce(Text key, Iterable<IntWritable> values, Context context)
                throws IOException, InterruptedException {
            int sum = 0;
            for (IntWritable val : values) {
                sum += val.get();
            }
            sumOut.set(sum);
            context.write(key, sumOut);
        }
    }

    private static final class TermDf {
        final String term;
        final int df;

        TermDf(String term, int df) {
            this.term = term;
            this.df = df;
        }

        String getTerm() {
            return term;
        }

        int getDf() {
            return df;
        }
    }

    /**
     * Runs the Clean + DF MapReduce job, moves {@code docs-*} outputs into {@code cleanedDocsDir},
     * filters and selects up to {@code vocabLimit} terms into {@code vocabOutFile}, and returns
     * the total valid document count.
     */
    public static long run(Configuration conf,
                           Path inputTsv,
                           Path cleanedDocsDir,
                           Path dfTempDir,
                           Path vocabOutFile,
                           int vocabLimit,
                           int minDf) throws IOException, InterruptedException, ClassNotFoundException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(inputTsv, "inputTsv must not be null");
        Objects.requireNonNull(cleanedDocsDir, "cleanedDocsDir must not be null");
        Objects.requireNonNull(dfTempDir, "dfTempDir must not be null");
        Objects.requireNonNull(vocabOutFile, "vocabOutFile must not be null");
        if (vocabLimit < 0) {
            throw new IllegalArgumentException("vocabLimit must be >= 0, got " + vocabLimit);
        }
        if (minDf < 1) {
            throw new IllegalArgumentException("minDf must be >= 1, got " + minDf);
        }

        FileSystem dfFs = FileSystem.get(dfTempDir.toUri(), conf);
        if (dfFs.exists(dfTempDir)) {
            dfFs.delete(dfTempDir, true);
        }

        Job job = Job.getInstance(conf, "CleanAndDfJob");
        job.setJarByClass(CleanAndDfJob.class);

        job.setInputFormatClass(TextInputFormat.class);
        FileInputFormat.addInputPath(job, inputTsv);

        job.setMapperClass(CleanAndDfMapper.class);
        job.setMapOutputKeyClass(Text.class);
        job.setMapOutputValueClass(IntWritable.class);

        job.setCombinerClass(DfSumReducer.class);
        job.setReducerClass(DfSumReducer.class);
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(IntWritable.class);
        job.setOutputFormatClass(TextOutputFormat.class);
        FileOutputFormat.setOutputPath(job, dfTempDir);

        MultipleOutputs.addNamedOutput(
                job,
                DOCS_OUTPUT_NAME,
                TextOutputFormat.class,
                NullWritable.class,
                Text.class
        );

        if (!job.waitForCompletion(true)) {
            throw new IOException("CleanAndDfJob failed");
        }

        long totalValidDocs = job.getCounters().findCounter(Counters.VALID_DOCS).getValue();

        moveCleanedDocParts(conf, dfFs, dfTempDir, cleanedDocsDir);

        List<TermDf> allTerms = readDfCounts(conf, dfFs, dfTempDir);
        List<TermDf> selectedVocab = selectBalancedVocab(allTerms, totalValidDocs, vocabLimit, minDf);
        writeVocabFile(conf, vocabOutFile, selectedVocab, totalValidDocs);

        return totalValidDocs;
    }

    private static void moveCleanedDocParts(Configuration conf,
                                            FileSystem dfFs,
                                            Path dfTempDir,
                                            Path cleanedDocsDir) throws IOException {
        FileSystem cleanFs = FileSystem.get(cleanedDocsDir.toUri(), conf);
        if (cleanFs.exists(cleanedDocsDir)) {
            cleanFs.delete(cleanedDocsDir, true);
        }
        cleanFs.mkdirs(cleanedDocsDir);

        boolean sameFs = dfFs.getUri().equals(cleanFs.getUri());
        FileStatus[] statuses = dfFs.listStatus(dfTempDir);
        String docsPrefix = DOCS_OUTPUT_NAME + "-";
        for (FileStatus status : statuses) {
            if (!status.isFile()) {
                continue;
            }
            String name = status.getPath().getName();
            if (!name.startsWith(docsPrefix)) {
                continue;
            }
            Path dest = new Path(cleanedDocsDir, name);
            if (sameFs) {
                if (!dfFs.rename(status.getPath(), dest)) {
                    throw new IOException("Failed to move cleaned doc file " + status.getPath() + " to " + dest);
                }
            } else {
                FileUtil.copy(dfFs, status.getPath(), cleanFs, dest, true, conf);
            }
        }
    }

    private static List<TermDf> readDfCounts(Configuration conf,
                                             FileSystem dfFs,
                                             Path dfTempDir) throws IOException {
        List<TermDf> terms = new ArrayList<>();
        FileStatus[] statuses = dfFs.listStatus(dfTempDir);
        for (FileStatus status : statuses) {
            if (!status.isFile()) {
                continue;
            }
            String name = status.getPath().getName();
            if (name.startsWith("_") || name.startsWith(".") || name.startsWith(DOCS_OUTPUT_NAME + "-")) {
                continue;
            }
            try (FSDataInputStream in = dfFs.open(status.getPath());
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    int tab = line.lastIndexOf('\t');
                    if (tab <= 0 || tab == line.length() - 1) {
                        continue;
                    }
                    String term = line.substring(0, tab);
                    int df = Integer.parseInt(line.substring(tab + 1).trim());
                    terms.add(new TermDf(term, df));
                }
            }
        }
        return terms;
    }

    private static List<TermDf> selectBalancedVocab(List<TermDf> allTerms,
                                                    long totalValidDocs,
                                                    int vocabLimit,
                                                    int minDf) {
        if (totalValidDocs <= 0 || vocabLimit == 0 || allTerms.isEmpty()) {
            return Collections.emptyList();
        }
        int maxDf = (int) (MAX_DF_RATIO * totalValidDocs);
        if (maxDf < minDf) {
            return Collections.emptyList();
        }

        List<TermDf> unigrams = new ArrayList<>();
        List<TermDf> bigrams = new ArrayList<>();
        for (TermDf td : allTerms) {
            if (td.df < minDf || td.df > maxDf) {
                continue;
            }
            if (isUnigram(td.term)) {
                unigrams.add(td);
            } else {
                bigrams.add(td);
            }
        }

        Comparator<TermDf> byDfDescThenTermAsc = Comparator
                .comparingInt(TermDf::getDf).reversed()
                .thenComparing(TermDf::getTerm);
        unigrams.sort(byDfDescThenTermAsc);
        bigrams.sort(byDfDescThenTermAsc);

        int maxUnigrams = (int) Math.round(vocabLimit * UNIGRAM_QUOTA_RATIO);
        int takeUnigrams = Math.min(unigrams.size(), maxUnigrams);

        List<TermDf> selected = new ArrayList<>(Math.min(vocabLimit, unigrams.size() + bigrams.size()));
        for (int i = 0; i < takeUnigrams; i++) {
            selected.add(unigrams.get(i));
        }

        int remainingSlots = vocabLimit - selected.size();
        int takeBigrams = Math.min(bigrams.size(), remainingSlots);
        for (int i = 0; i < takeBigrams; i++) {
            selected.add(bigrams.get(i));
        }

        // Backfill from remaining unigrams if bigrams did not fill the remaining quota
        int backfillIdx = takeUnigrams;
        while (selected.size() < vocabLimit && backfillIdx < unigrams.size()) {
            selected.add(unigrams.get(backfillIdx++));
        }

        selected.sort(byDfDescThenTermAsc);
        return selected;
    }

    static boolean isUnigram(String term) {
        return !term.contains("_") || SPECIAL_UNIGRAMS.contains(term);
    }

    private static void writeVocabFile(Configuration conf,
                                       Path vocabOutFile,
                                       List<TermDf> selectedVocab,
                                       long totalValidDocs) throws IOException {
        FileSystem vocabFs = FileSystem.get(vocabOutFile.toUri(), conf);
        Path parent = vocabOutFile.getParent();
        if (parent != null) {
            vocabFs.mkdirs(parent);
        }

        try (FSDataOutputStream out = vocabFs.create(vocabOutFile, true);
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            for (int termId = 0; termId < selectedVocab.size(); termId++) {
                TermDf td = selectedVocab.get(termId);
                double idf = Math.log((totalValidDocs + 1.0) / (td.df + 1.0));
                writer.write(td.term);
                writer.write('\t');
                writer.write(Integer.toString(termId));
                writer.write('\t');
                writer.write(Integer.toString(td.df));
                writer.write('\t');
                writer.write(Double.toString(idf));
                writer.write('\n');
            }
        }
    }
}
