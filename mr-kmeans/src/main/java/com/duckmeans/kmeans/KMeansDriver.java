package com.duckmeans.kmeans;

import com.duckmeans.model.ClusterPartialSumWritable;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Counters;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.TaskCounter;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.input.SequenceFileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.mapreduce.lib.output.TextOutputFormat;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Stage 4 iterative Spherical K-Means MapReduce driver supporting {@code basic},
 * {@code combiner}, and {@code inmapper} execution modes.
 */
public final class KMeansDriver {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private KMeansDriver() {
    }

    public static final class IterationMetrics {
        private final int iteration;
        private final double sse;
        private final double maxShift;
        private final long durationMs;
        private final long mapInputRecords;
        private final long mapOutputRecords;
        private final long mapOutputBytes;
        private final long combineInputRecords;
        private final long combineOutputRecords;
        private final long reduceShuffleBytes;
        private final int emptyClusters;

        public IterationMetrics(int iteration,
                                double sse,
                                double maxShift,
                                long durationMs,
                                long mapInputRecords,
                                long mapOutputRecords,
                                long mapOutputBytes,
                                long combineInputRecords,
                                long combineOutputRecords,
                                long reduceShuffleBytes,
                                int emptyClusters) {
            this.iteration = iteration;
            this.sse = sse;
            this.maxShift = maxShift;
            this.durationMs = durationMs;
            this.mapInputRecords = mapInputRecords;
            this.mapOutputRecords = mapOutputRecords;
            this.mapOutputBytes = mapOutputBytes;
            this.combineInputRecords = combineInputRecords;
            this.combineOutputRecords = combineOutputRecords;
            this.reduceShuffleBytes = reduceShuffleBytes;
            this.emptyClusters = emptyClusters;
        }

        public int getIteration() {
            return iteration;
        }

        public double getSse() {
            return sse;
        }

        public double getMaxShift() {
            return maxShift;
        }

        public long getDurationMs() {
            return durationMs;
        }

        public long getMapInputRecords() {
            return mapInputRecords;
        }

        public long getMapOutputRecords() {
            return mapOutputRecords;
        }

        public long getMapOutputBytes() {
            return mapOutputBytes;
        }

        public long getCombineInputRecords() {
            return combineInputRecords;
        }

        public long getCombineOutputRecords() {
            return combineOutputRecords;
        }

        public long getReduceShuffleBytes() {
            return reduceShuffleBytes;
        }

        public int getEmptyClusters() {
            return emptyClusters;
        }
    }

    public static final class KMeansRunResult {
        private final Path finalCentroidsFile;
        private final int iterations;
        private final boolean converged;
        private final double finalMaxShift;
        private final List<IterationMetrics> iterationMetrics;

        public KMeansRunResult(Path finalCentroidsFile,
                               int iterations,
                               boolean converged,
                               double finalMaxShift,
                               List<IterationMetrics> iterationMetrics) {
            this.finalCentroidsFile = finalCentroidsFile;
            this.iterations = iterations;
            this.converged = converged;
            this.finalMaxShift = finalMaxShift;
            this.iterationMetrics = Collections.unmodifiableList(new ArrayList<>(iterationMetrics));
        }

        public Path getFinalCentroidsFile() {
            return finalCentroidsFile;
        }

        public int getIterations() {
            return iterations;
        }

        public boolean isConverged() {
            return converged;
        }

        public double getFinalMaxShift() {
            return finalMaxShift;
        }

        public List<IterationMetrics> getIterationMetrics() {
            return iterationMetrics;
        }
    }

    /**
     * Executes iterative Spherical K-Means up to {@code maxIter} iterations or until
     * {@code maxShift < tol}, writing {@code runDir/centroids/iter_N/centroids.tsv} and
     * {@code runDir/metrics_iter.json}.
     */
    public static KMeansRunResult run(Configuration conf,
                                      Path vectorsDir,
                                      Path initCentroidsFile,
                                      Path runDir,
                                      int k,
                                      int vocabSize,
                                      String mode,
                                      double tol,
                                      int maxIter) throws IOException, InterruptedException, ClassNotFoundException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(vectorsDir, "vectorsDir must not be null");
        Objects.requireNonNull(initCentroidsFile, "initCentroidsFile must not be null");
        Objects.requireNonNull(runDir, "runDir must not be null");
        Objects.requireNonNull(mode, "mode must not be null");

        if (k <= 0) {
            throw new IllegalArgumentException("k must be > 0, got " + k);
        }
        if (vocabSize <= 0) {
            throw new IllegalArgumentException("vocabSize must be > 0, got " + vocabSize);
        }
        if (tol < 0.0) {
            throw new IllegalArgumentException("tol must be >= 0, got " + tol);
        }
        if (maxIter <= 0) {
            throw new IllegalArgumentException("maxIter must be > 0, got " + maxIter);
        }

        String normalizedMode = mode.trim().toLowerCase(Locale.ROOT);
        if (!"basic".equals(normalizedMode)
                && !"combiner".equals(normalizedMode)
                && !"inmapper".equals(normalizedMode)) {
            throw new IllegalArgumentException("Unsupported mode: " + mode + " (expected basic, combiner, or inmapper)");
        }

        FileSystem fs = FileSystem.get(runDir.toUri(), conf);
        if (!fs.exists(runDir)) {
            fs.mkdirs(runDir);
        }

        double[][] prevCentroids = CentroidIO.loadCentroidsDense(initCentroidsFile, conf, k, vocabSize);
        Path iter0File = new Path(runDir, "centroids/iter_0/centroids.tsv");
        if (!fs.makeQualified(initCentroidsFile).equals(fs.makeQualified(iter0File))) {
            CentroidIO.writeCentroidsDense(iter0File, conf, prevCentroids);
        }

        Path tmpRoot = new Path(runDir, "_tmp");
        List<IterationMetrics> metricsList = new ArrayList<>(maxIter);
        Path finalCentroidsFile = iter0File;
        boolean converged = false;
        double finalMaxShift = 0.0;
        int iterationsRun = 0;

        // Vòng lặp K-Means trên YARN: mỗi vòng lặp nộp 1 MapReduce Job độc lập đọc lại cùng SequenceFile vectorsDir.
        for (int iter = 1; iter <= maxIter; iter++) {
            Path prevCentroidsFile = new Path(runDir, "centroids/iter_" + (iter - 1) + "/centroids.tsv");
            Path qualifiedPrev = fs.makeQualified(prevCentroidsFile);

            Path mrOutDir = new Path(tmpRoot, "iter_" + iter);
            if (fs.exists(mrOutDir)) {
                fs.delete(mrOutDir, true);
            }

            Configuration jobConf = new Configuration(conf);
            jobConf.setInt(CentroidIO.CONF_K, k);
            jobConf.setInt(CentroidIO.CONF_VOCAB_SIZE, vocabSize);
            jobConf.set(CentroidIO.CONF_CENTROIDS_URI, qualifiedPrev.toString());

            Job job = Job.getInstance(jobConf, "KMeans-" + normalizedMode + "-iter-" + iter);
            job.setJarByClass(KMeansDriver.class);
            // Phát tán tệp tâm cụm vòng (iter-1) tới ổ cục bộ mọi Mapper qua Hadoop DistributedCache.
            job.addCacheFile(qualifiedPrev.toUri());

            job.setInputFormatClass(SequenceFileInputFormat.class);
            FileInputFormat.addInputPath(job, vectorsDir);

            configureMode(job, normalizedMode);
            job.setMapOutputKeyClass(IntWritable.class);
            job.setMapOutputValueClass(ClusterPartialSumWritable.class);

            job.setReducerClass(KMeansReducer.class);
            job.setNumReduceTasks(1);
            job.setOutputKeyClass(IntWritable.class);
            job.setOutputValueClass(Text.class);
            job.setOutputFormatClass(TextOutputFormat.class);
            FileOutputFormat.setOutputPath(job, mrOutDir);

            long startNs = System.nanoTime();
            boolean ok = job.waitForCompletion(true);
            long durationMs = (System.nanoTime() - startNs) / 1_000_000L;
            if (!ok) {
                throw new IOException("KMeans iteration " + iter + " failed (mode=" + normalizedMode + ")");
            }

            double[][] newCentroids = new double[k][vocabSize];
            boolean[] seen = new boolean[k];
            mergeReducerOutput(mrOutDir, conf, newCentroids, seen, k, vocabSize);
            fs.delete(mrOutDir, true);

            // Cơ chế chống cụm rỗng: nếu cụm c không có câu hỏi nào được gán ở vòng này, giữ lại tâm chuẩn L2 của vòng trước.
            int emptyClusters = 0;
            for (int c = 0; c < k; c++) {
                if (!seen[c]) {
                    emptyClusters++;
                    System.arraycopy(prevCentroids[c], 0, newCentroids[c], 0, vocabSize);
                }
            }

            Path iterCentroidsFile = new Path(runDir, "centroids/iter_" + iter + "/centroids.tsv");
            CentroidIO.writeCentroidsDense(iterCentroidsFile, conf, newCentroids);

            // Kiểm tra độ dịch chuyển tâm cụm lớn nhất (maxShift = max d_cos(c_mới, c_cũ)) để xét điều kiện hội tụ.
            double maxShift = 0.0;
            for (int c = 0; c < k; c++) {
                double shift = CentroidIO.cosineDistance(newCentroids[c], prevCentroids[c]);
                if (shift > maxShift) {
                    maxShift = shift;
                }
            }

            // Đọc bộ đếm thực tế của Hadoop (TaskCounter) để lập bảng đối chiếu 3 chiến lược Shuffle (basic / combiner / inmapper).
            Counters counters = job.getCounters();
            double sse = counters.findCounter(KMeansCounters.SSE_SCALED).getValue() / 1_000_000.0;
            long mapInputRecords = counters.findCounter(TaskCounter.MAP_INPUT_RECORDS).getValue();
            long mapOutputRecords = counters.findCounter(TaskCounter.MAP_OUTPUT_RECORDS).getValue();
            long mapOutputBytes = counters.findCounter(TaskCounter.MAP_OUTPUT_BYTES).getValue();
            long combineInputRecords = counters.findCounter(TaskCounter.COMBINE_INPUT_RECORDS).getValue();
            long combineOutputRecords = counters.findCounter(TaskCounter.COMBINE_OUTPUT_RECORDS).getValue();
            long reduceShuffleBytes = counters.findCounter(TaskCounter.REDUCE_SHUFFLE_BYTES).getValue();

            metricsList.add(new IterationMetrics(
                    iter,
                    sse,
                    maxShift,
                    durationMs,
                    mapInputRecords,
                    mapOutputRecords,
                    mapOutputBytes,
                    combineInputRecords,
                    combineOutputRecords,
                    reduceShuffleBytes,
                    emptyClusters
            ));

            prevCentroids = newCentroids;
            finalCentroidsFile = iterCentroidsFile;
            finalMaxShift = maxShift;
            iterationsRun = iter;

            if (maxShift < tol) {
                converged = true;
                break;
            }
        }

        if (fs.exists(tmpRoot)) {
            fs.delete(tmpRoot, true);
        }

        Path metricsFile = new Path(runDir, "metrics_iter.json");
        try (FSDataOutputStream out = fs.create(metricsFile, true);
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            writer.write(GSON.toJson(metricsList));
        }

        return new KMeansRunResult(finalCentroidsFile, iterationsRun, converged, finalMaxShift, metricsList);
    }

    // Chuyển đổi 3 kiến trúc pha Shuffle trên cùng 1 khung Driver & Reducer để thí nghiệm đối chứng công bằng.
    private static void configureMode(Job job, String mode) {
        switch (mode) {
            case "basic":
                job.setMapperClass(KMeansBasicMapper.class);
                break;
            case "combiner":
                job.setMapperClass(KMeansBasicMapper.class);
                job.setCombinerClass(KMeansCombiner.class);
                break;
            case "inmapper":
                job.setMapperClass(KMeansInMapper.class);
                break;
            default:
                throw new IllegalArgumentException("Unsupported mode: " + mode);
        }
    }

    private static void mergeReducerOutput(Path mrOutDir,
                                           Configuration conf,
                                           double[][] targetCentroids,
                                           boolean[] seen,
                                           int k,
                                           int vocabSize) throws IOException {
        FileSystem fs = FileSystem.get(mrOutDir.toUri(), conf);
        FileStatus[] statuses = fs.listStatus(mrOutDir);
        if (statuses == null) {
            return;
        }
        for (FileStatus status : statuses) {
            String name = status.getPath().getName();
            if (!status.isFile() || name.startsWith("_") || name.startsWith(".")) {
                continue;
            }
            try (FSDataInputStream in = fs.open(status.getPath());
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty()) {
                        continue;
                    }
                    int tabIdx = line.indexOf('\t');
                    if (tabIdx <= 0) {
                        throw new IOException("Malformed reducer centroid line: " + line);
                    }
                    int clusterId = Integer.parseInt(line.substring(0, tabIdx).trim());
                    if (clusterId < 0 || clusterId >= k) {
                        throw new IOException("Cluster ID out of bounds in reducer output: " + clusterId);
                    }
                    if (targetCentroids[clusterId].length != vocabSize) {
                        throw new IllegalStateException("Unexpected centroid dimension");
                    }
                    CentroidIO.parseVectorInto(line.substring(tabIdx + 1), targetCentroids[clusterId]);
                    seen[clusterId] = true;
                }
            }
        }
    }
}
