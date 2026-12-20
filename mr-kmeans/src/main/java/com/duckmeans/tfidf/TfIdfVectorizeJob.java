package com.duckmeans.tfidf;

import com.duckmeans.model.SparseVectorWritable;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.input.TextInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.mapreduce.lib.output.SequenceFileOutputFormat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Stage 2b MapReduce job (map-only): loads {@code vocab.tsv} via DistributedCache
 * (with {@code LocalJobRunner} URI fallback), converts cleaned document TF lines into
 * L2-normalized TF-IDF {@link SparseVectorWritable} records, and writes binary
 * {@code SequenceFile<IntWritable, SparseVectorWritable>} output.
 */
public final class TfIdfVectorizeJob {

    public static final String VOCAB_CACHE_SYMLINK = "vocab.tsv";
    static final String CONF_VOCAB_URI = "duckmeans.tfidf.vocab.uri";

    public enum Counters {
        VECTORIZED_DOCS,
        SKIPPED_ZERO_VECTOR_DOCS,
        MALFORMED_CLEAN_LINES
    }

    private TfIdfVectorizeJob() {
    }

    private static final class VocabEntry {
        final int termId;
        final double idf;

        VocabEntry(int termId, double idf) {
            this.termId = termId;
            this.idf = idf;
        }
    }

    // Job Map-only (0 Reducer): mỗi Mapper nạp sẵn từ điển vocab.tsv (15.000 từ) vào RAM qua DistributedCache,
    // chuyển trực tiếp từng câu thành vector TF-IDF chuẩn L2 và ghi ra SequenceFile nhị phân cho K-Means.
    public static final class VectorizeMapper extends Mapper<LongWritable, Text, IntWritable, SparseVectorWritable> {

        private final Map<String, VocabEntry> vocab = new HashMap<>();
        private final IntWritable docIdOut = new IntWritable();

        @Override
        protected void setup(Context context) throws IOException {
            loadVocabulary(context);
        }

        @Override
        protected void map(LongWritable key, Text value, Context context)
                throws IOException, InterruptedException {
            if (vocab.isEmpty()) {
                context.getCounter(Counters.SKIPPED_ZERO_VECTOR_DOCS).increment(1L);
                return;
            }

            String line = value.toString();
            int tabIdx = line.indexOf('\t');
            if (tabIdx <= 0 || tabIdx == line.length() - 1) {
                context.getCounter(Counters.MALFORMED_CLEAN_LINES).increment(1L);
                return;
            }

            int docId;
            try {
                docId = Integer.parseInt(line.substring(0, tabIdx).trim());
            } catch (NumberFormatException ex) {
                context.getCounter(Counters.MALFORMED_CLEAN_LINES).increment(1L);
                return;
            }

            String termsPart = line.substring(tabIdx + 1);
            String[] entries = termsPart.split(",");
            int[] indices = new int[entries.length];
            float[] weights = new float[entries.length];
            int count = 0;

            for (String entry : entries) {
                int colonIdx = entry.indexOf(':');
                if (colonIdx <= 0 || colonIdx == entry.length() - 1) {
                    continue;
                }
                String term = entry.substring(0, colonIdx);
                VocabEntry vocabEntry = vocab.get(term);
                if (vocabEntry == null) {
                    continue;
                }
                int tf;
                try {
                    tf = Integer.parseInt(entry.substring(colonIdx + 1));
                } catch (NumberFormatException ex) {
                    continue;
                }
                if (tf <= 0) {
                    continue;
                }
                // Trọng số Sublinear TF-IDF: (1 + ln(tf)) * idf giúp giảm độ lấn át của các từ lặp lại quá nhiều lần.
                double tfidf = (1.0 + Math.log(tf)) * vocabEntry.idf;
                if (tfidf <= 0.0 || Double.isNaN(tfidf) || Double.isInfinite(tfidf)) {
                    continue;
                }
                indices[count] = vocabEntry.termId;
                weights[count] = (float) tfidf;
                count++;
            }

            if (count == 0) {
                context.getCounter(Counters.SKIPPED_ZERO_VECTOR_DOCS).increment(1L);
                return;
            }

            // Đóng gói thành SparseVectorWritable (tự sắp xếp indices tăng dần) và chuẩn hóa L2 về mặt cầu đơn vị.
            SparseVectorWritable vector = new SparseVectorWritable(
                    Arrays.copyOf(indices, count),
                    Arrays.copyOf(weights, count)
            );
            vector.l2Normalize();
            double norm = vector.norm2();
            if (norm <= 0.0 || Double.isNaN(norm) || Double.isInfinite(norm)) {
                context.getCounter(Counters.SKIPPED_ZERO_VECTOR_DOCS).increment(1L);
                return;
            }

            docIdOut.set(docId);
            context.write(docIdOut, vector);
            context.getCounter(Counters.VECTORIZED_DOCS).increment(1L);
        }

        private void loadVocabulary(Context context) throws IOException {
            File localSymlink = new File(VOCAB_CACHE_SYMLINK);
            if (localSymlink.isFile() && localSymlink.canRead()) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(new FileInputStream(localSymlink), StandardCharsets.UTF_8))) {
                    parseVocabLines(reader);
                }
                return;
            }

            Configuration conf = context.getConfiguration();
            URI[] cacheFiles = context.getCacheFiles();
            if (cacheFiles != null && cacheFiles.length > 0) {
                URI rawUri = cacheFiles[0];
                Path cachePath = new Path(rawUri.getScheme(), rawUri.getAuthority(), rawUri.getPath());
                FileSystem fs = FileSystem.get(cachePath.toUri(), conf);
                try (FSDataInputStream in = fs.open(cachePath);
                     BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    parseVocabLines(reader);
                }
                return;
            }

            String fallbackUri = conf.get(CONF_VOCAB_URI);
            if (fallbackUri != null && !fallbackUri.isEmpty()) {
                Path fallbackPath = new Path(fallbackUri);
                FileSystem fs = FileSystem.get(fallbackPath.toUri(), conf);
                try (FSDataInputStream in = fs.open(fallbackPath);
                     BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    parseVocabLines(reader);
                }
                return;
            }

            throw new IOException("Vocabulary file not found in DistributedCache or configuration");
        }

        private void parseVocabLines(BufferedReader reader) throws IOException {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                String[] cols = line.split("\t", -1);
                if (cols.length < 4) {
                    continue;
                }
                String term = cols[0];
                int termId = Integer.parseInt(cols[1]);
                double idf = Double.parseDouble(cols[3]);
                vocab.put(term, new VocabEntry(termId, idf));
            }
        }
    }

    /**
     * Runs the map-only TF-IDF vectorization job and returns the number of vectorized documents.
     */
    public static long run(Configuration conf,
                           Path cleanedDocsDir,
                           Path vocabFile,
                           Path vectorsSeqDir,
                           long totalDocs) throws IOException, InterruptedException, ClassNotFoundException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(cleanedDocsDir, "cleanedDocsDir must not be null");
        Objects.requireNonNull(vocabFile, "vocabFile must not be null");
        Objects.requireNonNull(vectorsSeqDir, "vectorsSeqDir must not be null");
        if (totalDocs < 0) {
            throw new IllegalArgumentException("totalDocs must be >= 0, got " + totalDocs);
        }

        FileSystem outFs = FileSystem.get(vectorsSeqDir.toUri(), conf);
        if (outFs.exists(vectorsSeqDir)) {
            outFs.delete(vectorsSeqDir, true);
        }

        FileSystem vocabFs = FileSystem.get(vocabFile.toUri(), conf);
        Path qualifiedVocab = vocabFs.makeQualified(vocabFile);

        Configuration jobConf = new Configuration(conf);
        jobConf.set(CONF_VOCAB_URI, qualifiedVocab.toString());

        Job job = Job.getInstance(jobConf, "TfIdfVectorizeJob");
        job.setJarByClass(TfIdfVectorizeJob.class);

        job.addCacheFile(URI.create(qualifiedVocab.toString() + "#" + VOCAB_CACHE_SYMLINK));

        job.setInputFormatClass(TextInputFormat.class);
        FileInputFormat.addInputPath(job, cleanedDocsDir);

        job.setMapperClass(VectorizeMapper.class);
        job.setNumReduceTasks(0);

        job.setOutputKeyClass(IntWritable.class);
        job.setOutputValueClass(SparseVectorWritable.class);
        job.setOutputFormatClass(SequenceFileOutputFormat.class);
        FileOutputFormat.setOutputPath(job, vectorsSeqDir);

        if (!job.waitForCompletion(true)) {
            throw new IOException("TfIdfVectorizeJob failed");
        }

        return job.getCounters().findCounter(Counters.VECTORIZED_DOCS).getValue();
    }
}
