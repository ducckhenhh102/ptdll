package com.duckmeans.eval;

import com.duckmeans.kmeans.CentroidIO;
import com.duckmeans.model.SparseVectorWritable;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.input.SequenceFileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.mapreduce.lib.output.TextOutputFormat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;

/**
 * Stage 5a Map-only job: loads final K-Means centroids via DistributedCache and assigns
 * each vectorized document to its nearest cluster, writing {@code docId\tclusterId\tcosineSim}.
 */
public final class ClusterAssignJob {

    public static final String CENTROIDS_SYMLINK = "centroids.tsv";

    public enum Counters {
        ASSIGNED_DOCS
    }

    private ClusterAssignJob() {
    }

    public static final class AssignMapper
            extends Mapper<IntWritable, SparseVectorWritable, IntWritable, Text> {

        private double[][] centroids;
        private final double[] bestDistScratch = new double[1];
        private final Text valueOut = new Text();

        @Override
        protected void setup(Context context) throws IOException {
            Configuration conf = context.getConfiguration();
            int k = conf.getInt(CentroidIO.CONF_K, 0);
            int vocabSize = conf.getInt(CentroidIO.CONF_VOCAB_SIZE, 0);
            this.centroids = CentroidIO.loadCentroidsFromContext(context, k, vocabSize);
        }

        @Override
        protected void map(IntWritable docId, SparseVectorWritable vec, Context context)
                throws IOException, InterruptedException {
            int bestK = CentroidIO.findNearestCluster(vec, centroids, bestDistScratch);
            double cosineSim = Math.max(-1.0, Math.min(1.0, vec.dot(centroids[bestK])));

            valueOut.set(bestK + "\t" + String.format(Locale.ROOT, "%.8f", cosineSim));
            context.write(docId, valueOut);
            context.getCounter(Counters.ASSIGNED_DOCS).increment(1L);
        }
    }

    /**
     * Runs the map-only assignment job, inferring {@code k} and required {@code vocabSize}
     * from {@code finalCentroids} (or {@code conf} if already set).
     */
    public static long run(Configuration conf,
                           Path vectorsDir,
                           Path finalCentroids,
                           Path assignOutDir) throws IOException, InterruptedException, ClassNotFoundException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(finalCentroids, "finalCentroids must not be null");
        int[] dims = inferCentroidDimensions(conf, finalCentroids);
        return run(conf, vectorsDir, finalCentroids, assignOutDir, dims[0], dims[1]);
    }

    /**
     * Runs the map-only assignment job with explicit {@code k} and {@code vocabSize}.
     */
    public static long run(Configuration conf,
                           Path vectorsDir,
                           Path finalCentroids,
                           Path assignOutDir,
                           int k,
                           int vocabSize) throws IOException, InterruptedException, ClassNotFoundException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(vectorsDir, "vectorsDir must not be null");
        Objects.requireNonNull(finalCentroids, "finalCentroids must not be null");
        Objects.requireNonNull(assignOutDir, "assignOutDir must not be null");
        if (k <= 0) {
            throw new IllegalArgumentException("k must be > 0, got " + k);
        }
        if (vocabSize <= 0) {
            throw new IllegalArgumentException("vocabSize must be > 0, got " + vocabSize);
        }

        FileSystem outFs = FileSystem.get(assignOutDir.toUri(), conf);
        if (outFs.exists(assignOutDir)) {
            outFs.delete(assignOutDir, true);
        }

        FileSystem centFs = FileSystem.get(finalCentroids.toUri(), conf);
        Path qualifiedCentroids = centFs.makeQualified(finalCentroids);

        Configuration jobConf = new Configuration(conf);
        jobConf.setInt(CentroidIO.CONF_K, k);
        jobConf.setInt(CentroidIO.CONF_VOCAB_SIZE, vocabSize);
        jobConf.set(CentroidIO.CONF_CENTROIDS_URI, qualifiedCentroids.toString());

        Job job = Job.getInstance(jobConf, "ClusterAssignJob");
        job.setJarByClass(ClusterAssignJob.class);
        job.addCacheFile(URI.create(qualifiedCentroids.toString() + "#" + CENTROIDS_SYMLINK));

        job.setInputFormatClass(SequenceFileInputFormat.class);
        FileInputFormat.addInputPath(job, vectorsDir);

        job.setMapperClass(AssignMapper.class);
        job.setNumReduceTasks(0);

        job.setOutputKeyClass(IntWritable.class);
        job.setOutputValueClass(Text.class);
        job.setOutputFormatClass(TextOutputFormat.class);
        FileOutputFormat.setOutputPath(job, assignOutDir);

        if (!job.waitForCompletion(true)) {
            throw new IOException("ClusterAssignJob failed");
        }

        return job.getCounters().findCounter(Counters.ASSIGNED_DOCS).getValue();
    }

    private static int[] inferCentroidDimensions(Configuration conf, Path finalCentroids) throws IOException {
        int maxClusterId = conf.getInt(CentroidIO.CONF_K, 0) - 1;
        int maxTermIdx = conf.getInt(CentroidIO.CONF_VOCAB_SIZE, 0) - 1;

        FileSystem fs = FileSystem.get(finalCentroids.toUri(), conf);
        try (FSDataInputStream in = fs.open(finalCentroids);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                int tabIdx = line.indexOf('\t');
                if (tabIdx <= 0) {
                    continue;
                }
                int clusterId = Integer.parseInt(line.substring(0, tabIdx).trim());
                if (clusterId > maxClusterId) {
                    maxClusterId = clusterId;
                }
                String encoded = line.substring(tabIdx + 1).trim();
                if (!encoded.isEmpty()) {
                    String[] entries = encoded.split(",");
                    for (String entry : entries) {
                        int colonIdx = entry.indexOf(':');
                        if (colonIdx > 0) {
                            int idx = Integer.parseInt(entry.substring(0, colonIdx).trim());
                            if (idx > maxTermIdx) {
                                maxTermIdx = idx;
                            }
                        }
                    }
                }
            }
        }

        int k = maxClusterId + 1;
        int vocabSize = Math.max(1, maxTermIdx + 1);
        return new int[]{k, vocabSize};
    }
}
