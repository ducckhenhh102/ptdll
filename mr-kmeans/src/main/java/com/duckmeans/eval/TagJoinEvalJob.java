package com.duckmeans.eval;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.FileUtil;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.NullWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.input.MultipleInputs;
import org.apache.hadoop.mapreduce.lib.input.TextInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.mapreduce.lib.output.TextOutputFormat;

import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Stage 5b post-clustering MapReduce evaluation job (Zero Tag Leakage):
 * performs a Reduce-side Join via {@link MultipleInputs} between cluster assignments
 * ({@code docId\tclusterId\tcosineSim}) and {@code tags.csv} ({@code Id,Tag}), producing:
 * <ul>
 *   <li>{@code tagCountsOutDir/part-r-*}: aggregated {@code clusterId\ttag\tcount}</li>
 *   <li>{@code tagCountsOutDir/doc_tags/part-r-*}: per-document {@code docId\tclusterId\ttag1,tag2,...}</li>
 * </ul>
 */
public final class TagJoinEvalJob {

    // Tiền tố phân biệt nguồn dữ liệu trong Reduce-side Join (MultipleInputs):
    // "C:" đánh dấu bản ghi đến từ kết quả gán cụm, "T:" đánh dấu bản ghi đến từ Tags.csv (Zero Tag Leakage).
    public static final String DOC_TAGS_SUBDIR = "doc_tags";
    private static final String PREFIX_CLUSTER = "C:";
    private static final String PREFIX_TAG = "T:";

    public enum Counters {
        JOINED_DOCS,
        UNMATCHED_TAG_DOCS
    }

    private TagJoinEvalJob() {
    }

    public static Path getDocTagsDir(Path tagCountsOutDir) {
        Objects.requireNonNull(tagCountsOutDir, "tagCountsOutDir must not be null");
        return new Path(tagCountsOutDir, DOC_TAGS_SUBDIR);
    }

    // Mapper nhánh 1: đọc kết quả gán cụm (docId\tclusterId\tcosineSim) và phát (docId, "C:<clusterId>").
    public static final class AssignMapper extends Mapper<LongWritable, Text, LongWritable, Text> {

        private final LongWritable docIdOut = new LongWritable();
        private final Text taggedValue = new Text();

        @Override
        protected void map(LongWritable key, Text value, Context context)
                throws IOException, InterruptedException {
            String line = value.toString();
            if (line.isEmpty()) {
                return;
            }
            String[] cols = line.split("\t", -1);
            if (cols.length < 2) {
                return;
            }
            try {
                long docId = Long.parseLong(cols[0].trim());
                int clusterId = Integer.parseInt(cols[1].trim());
                docIdOut.set(docId);
                taggedValue.set(PREFIX_CLUSTER + clusterId);
                context.write(docIdOut, taggedValue);
            } catch (NumberFormatException ignored) {
                // Skip malformed assignment lines
            }
        }
    }

    // Mapper nhánh 2: đọc tệp Tags.csv hậu kiểm (Id,Tag) và phát (docId, "T:<tag>").
    public static final class TagCsvMapper extends Mapper<LongWritable, Text, LongWritable, Text> {

        private final LongWritable docIdOut = new LongWritable();
        private final Text taggedValue = new Text();

        @Override
        protected void map(LongWritable key, Text value, Context context)
                throws IOException, InterruptedException {
            String line = value.toString();
            if (line.trim().isEmpty()) {
                return;
            }
            String idStr;
            String tag;
            if (line.indexOf('"') < 0) {
                int comma = line.indexOf(',');
                if (comma <= 0 || comma == line.length() - 1) {
                    return;
                }
                idStr = line.substring(0, comma).trim();
                tag = line.substring(comma + 1).trim().toLowerCase(Locale.ROOT);
            } else {
                try (CSVParser parser = CSVParser.parse(line, CSVFormat.DEFAULT)) {
                    Iterator<CSVRecord> it = parser.iterator();
                    CSVRecord record = it.hasNext() ? it.next() : null;
                    if (record == null || record.size() < 2) {
                        return;
                    }
                    idStr = record.get(0).trim();
                    tag = record.get(1).trim().toLowerCase(Locale.ROOT);
                } catch (Exception ex) {
                    return;
                }
            }

            if ("id".equalsIgnoreCase(idStr) || tag.isEmpty()) {
                return;
            }

            try {
                long docId = Long.parseLong(idStr);
                docIdOut.set(docId);
                taggedValue.set(PREFIX_TAG + tag);
                context.write(docIdOut, taggedValue);
            } catch (NumberFormatException ignored) {
                // Skip header or malformed ID lines
            }
        }
    }

    // Reducer nối 2 nhánh theo chung khóa docId: ghép 1 mã cụm ("C:") với toàn bộ tập thẻ ("T:") của câu hỏi đó.
    public static final class JoinReducer extends Reducer<LongWritable, Text, NullWritable, Text> {

        private final Text lineOut = new Text();

        @Override
        protected void reduce(LongWritable docId, Iterable<Text> values, Context context)
                throws IOException, InterruptedException {
            String clusterId = null;
            Set<String> tags = new LinkedHashSet<>();

            for (Text val : values) {
                String raw = val.toString();
                if (raw.startsWith(PREFIX_CLUSTER)) {
                    clusterId = raw.substring(PREFIX_CLUSTER.length());
                } else if (raw.startsWith(PREFIX_TAG)) {
                    String tag = raw.substring(PREFIX_TAG.length());
                    if (!tag.isEmpty()) {
                        tags.add(tag);
                    }
                }
            }

            if (clusterId == null) {
                context.getCounter(Counters.UNMATCHED_TAG_DOCS).increment(1L);
                return;
            }

            context.getCounter(Counters.JOINED_DOCS).increment(1L);
            String joinedTags = tags.isEmpty() ? "" : String.join(",", tags);
            lineOut.set(docId.get() + "\t" + clusterId + "\t" + joinedTags);
            context.write(NullWritable.get(), lineOut);
        }
    }

    public static final class TagCountMapper extends Mapper<LongWritable, Text, Text, LongWritable> {

        private static final LongWritable ONE = new LongWritable(1L);
        private final Text keyOut = new Text();

        @Override
        protected void map(LongWritable key, Text value, Context context)
                throws IOException, InterruptedException {
            String line = value.toString();
            if (line.isEmpty()) {
                return;
            }
            String[] cols = line.split("\t", -1);
            if (cols.length < 3 || cols[2].isEmpty()) {
                return;
            }
            String clusterId = cols[1].trim();
            String[] tags = cols[2].split(",");
            for (String tag : tags) {
                String trimmed = tag.trim();
                if (!trimmed.isEmpty()) {
                    keyOut.set(clusterId + "\t" + trimmed);
                    context.write(keyOut, ONE);
                }
            }
        }
    }

    public static final class TagCountReducer extends Reducer<Text, LongWritable, Text, LongWritable> {

        private final LongWritable sumOut = new LongWritable();

        @Override
        protected void reduce(Text key, Iterable<LongWritable> values, Context context)
                throws IOException, InterruptedException {
            long sum = 0L;
            for (LongWritable v : values) {
                sum += v.get();
            }
            sumOut.set(sum);
            context.write(key, sumOut);
        }
    }

    /**
     * Executes the Reduce-side Join between {@code assignDir} and {@code rawTagsCsv},
     * writing aggregated {@code clusterId\ttag\tcount} files into {@code tagCountsOutDir}
     * and per-document joined tags into {@code tagCountsOutDir/doc_tags}.
     *
     * @return number of joined documents from {@code assignDir}
     */
    public static long run(Configuration conf,
                           Path assignDir,
                           Path rawTagsCsv,
                           Path tagCountsOutDir) throws IOException, InterruptedException, ClassNotFoundException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(assignDir, "assignDir must not be null");
        Objects.requireNonNull(rawTagsCsv, "rawTagsCsv must not be null");
        Objects.requireNonNull(tagCountsOutDir, "tagCountsOutDir must not be null");

        FileSystem outFs = FileSystem.get(tagCountsOutDir.toUri(), conf);
        if (outFs.exists(tagCountsOutDir)) {
            outFs.delete(tagCountsOutDir, true);
        }

        Path parentDir = tagCountsOutDir.getParent();
        Path tmpDocTagsDir = parentDir != null
                ? new Path(parentDir, "tmp-doc-tags-" + System.nanoTime())
                : new Path("tmp-doc-tags-" + System.nanoTime());
        FileSystem tmpFs = FileSystem.get(tmpDocTagsDir.toUri(), conf);
        if (tmpFs.exists(tmpDocTagsDir)) {
            tmpFs.delete(tmpDocTagsDir, true);
        }

        try {
            Job joinJob = Job.getInstance(conf, "TagJoinEvalJob-Join");
            joinJob.setJarByClass(TagJoinEvalJob.class);

            MultipleInputs.addInputPath(joinJob, assignDir, TextInputFormat.class, AssignMapper.class);
            MultipleInputs.addInputPath(joinJob, rawTagsCsv, TextInputFormat.class, TagCsvMapper.class);

            joinJob.setMapOutputKeyClass(LongWritable.class);
            joinJob.setMapOutputValueClass(Text.class);

            joinJob.setReducerClass(JoinReducer.class);
            joinJob.setOutputKeyClass(NullWritable.class);
            joinJob.setOutputValueClass(Text.class);
            joinJob.setOutputFormatClass(TextOutputFormat.class);
            FileOutputFormat.setOutputPath(joinJob, tmpDocTagsDir);

            if (!joinJob.waitForCompletion(true)) {
                throw new IOException("TagJoinEvalJob join stage failed");
            }
            long joinedDocs = joinJob.getCounters().findCounter(Counters.JOINED_DOCS).getValue();

            Job countJob = Job.getInstance(conf, "TagJoinEvalJob-Count");
            countJob.setJarByClass(TagJoinEvalJob.class);

            countJob.setInputFormatClass(TextInputFormat.class);
            FileInputFormat.addInputPath(countJob, tmpDocTagsDir);

            countJob.setMapperClass(TagCountMapper.class);
            countJob.setMapOutputKeyClass(Text.class);
            countJob.setMapOutputValueClass(LongWritable.class);

            countJob.setCombinerClass(TagCountReducer.class);
            countJob.setReducerClass(TagCountReducer.class);
            countJob.setOutputKeyClass(Text.class);
            countJob.setOutputValueClass(LongWritable.class);
            countJob.setOutputFormatClass(TextOutputFormat.class);
            FileOutputFormat.setOutputPath(countJob, tagCountsOutDir);

            if (!countJob.waitForCompletion(true)) {
                throw new IOException("TagJoinEvalJob count stage failed");
            }

            Path destDocTagsDir = getDocTagsDir(tagCountsOutDir);
            if (tmpFs.getUri().equals(outFs.getUri())) {
                if (!outFs.rename(tmpDocTagsDir, destDocTagsDir)) {
                    throw new IOException("Failed to move " + tmpDocTagsDir + " to " + destDocTagsDir);
                }
            } else {
                FileUtil.copy(tmpFs, tmpDocTagsDir, outFs, destDocTagsDir, true, conf);
            }

            return joinedDocs;
        } finally {
            if (tmpFs.exists(tmpDocTagsDir)) {
                tmpFs.delete(tmpDocTagsDir, true);
            }
        }
    }
}
