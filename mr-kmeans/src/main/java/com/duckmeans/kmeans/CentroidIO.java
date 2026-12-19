package com.duckmeans.kmeans;

import com.duckmeans.model.SparseVectorWritable;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.mapreduce.Mapper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.IntFunction;

/**
 * Serialization and dense-matrix caching utilities for Spherical K-Means centroids.
 *
 * <p>Centroid files use the line format {@code clusterId\tidx:val,idx:val,...}
 * with strictly ascending indices and values whose magnitude exceeds {@value #SPARSE_EPSILON}.
 */
public final class CentroidIO {

    public static final String CONF_K = "duckmeans.kmeans.k";
    public static final String CONF_VOCAB_SIZE = "duckmeans.kmeans.vocab.size";
    public static final String CONF_CENTROIDS_URI = "duckmeans.kmeans.centroids.uri";
    public static final double SPARSE_EPSILON = 1e-7;

    private CentroidIO() {
    }

    /**
     * Loads {@code k x vocabSize} dense centroids from a file on Hadoop {@link FileSystem}.
     */
    public static double[][] loadCentroidsDense(Path centroidsFile,
                                                Configuration conf,
                                                int k,
                                                int vocabSize) throws IOException {
        Objects.requireNonNull(centroidsFile, "centroidsFile must not be null");
        Objects.requireNonNull(conf, "conf must not be null");
        validateDimensions(k, vocabSize);

        FileSystem fs = FileSystem.get(centroidsFile.toUri(), conf);
        try (FSDataInputStream in = fs.open(centroidsFile);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return parseCentroidsDense(reader, k, vocabSize);
        }
    }

    /**
     * Loads centroids inside a {@link Mapper} setup, preferring {@code context.getCacheFiles()}
     * (stripping any {@code #fragment}) over local symlink or {@value #CONF_CENTROIDS_URI} fallback
     * so {@code LocalJobRunner} working-directory files cannot shadow the iteration's centroids.
     */
    public static double[][] loadCentroidsFromContext(Mapper<?, ?, ?, ?>.Context context,
                                                      int k,
                                                      int vocabSize) throws IOException {
        Objects.requireNonNull(context, "context must not be null");
        validateDimensions(k, vocabSize);

        Configuration conf = context.getConfiguration();
        URI[] cacheFiles = context.getCacheFiles();
        if (cacheFiles != null && cacheFiles.length > 0) {
            URI rawUri = cacheFiles[0];
            Path cachePath = new Path(rawUri.getScheme(), rawUri.getAuthority(), rawUri.getPath());
            FileSystem fs = FileSystem.get(cachePath.toUri(), conf);
            if (fs.exists(cachePath)) {
                return loadCentroidsDense(cachePath, conf, k, vocabSize);
            }
            String fragment = rawUri.getFragment();
            if (fragment != null && !fragment.isEmpty()) {
                File symlink = new File(fragment);
                if (symlink.isFile() && symlink.canRead()) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(new FileInputStream(symlink), StandardCharsets.UTF_8))) {
                        return parseCentroidsDense(reader, k, vocabSize);
                    }
                }
            }
        }

        String fallbackUri = conf.get(CONF_CENTROIDS_URI);
        if (fallbackUri != null && !fallbackUri.isEmpty()) {
            return loadCentroidsDense(new Path(fallbackUri), conf, k, vocabSize);
        }

        throw new IOException("Centroids file not found in DistributedCache or configuration (" + CONF_CENTROIDS_URI + ")");
    }

    static double[][] parseCentroidsDense(BufferedReader reader, int k, int vocabSize) throws IOException {
        double[][] centroids = new double[k][vocabSize];
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isEmpty()) {
                continue;
            }
            int tabIdx = line.indexOf('\t');
            if (tabIdx <= 0) {
                throw new IOException("Malformed centroid line (missing tab): " + line);
            }
            int clusterId;
            try {
                clusterId = Integer.parseInt(line.substring(0, tabIdx).trim());
            } catch (NumberFormatException ex) {
                throw new IOException("Invalid clusterId in centroid line: " + line, ex);
            }
            if (clusterId < 0 || clusterId >= k) {
                throw new IOException("Cluster ID " + clusterId + " out of bounds [0, " + k + ")");
            }
            Arrays.fill(centroids[clusterId], 0.0);
            String encoded = line.substring(tabIdx + 1);
            parseVectorInto(encoded, centroids[clusterId]);
        }
        return centroids;
    }

    public static void parseVectorInto(String encoded, double[] target) throws IOException {
        Objects.requireNonNull(target, "target must not be null");
        if (encoded == null || encoded.trim().isEmpty()) {
            return;
        }
        String[] entries = encoded.split(",");
        for (String entry : entries) {
            if (entry.isEmpty()) {
                continue;
            }
            int colonIdx = entry.indexOf(':');
            if (colonIdx <= 0 || colonIdx == entry.length() - 1) {
                throw new IOException("Malformed sparse entry in centroid: " + entry);
            }
            int idx;
            double val;
            try {
                idx = Integer.parseInt(entry.substring(0, colonIdx).trim());
                val = Double.parseDouble(entry.substring(colonIdx + 1).trim());
            } catch (NumberFormatException ex) {
                throw new IOException("Invalid numeric entry in centroid: " + entry, ex);
            }
            if (idx < 0 || idx >= target.length) {
                throw new IOException("Term index " + idx + " out of bounds [0, " + target.length + ")");
            }
            if (Double.isNaN(val) || Double.isInfinite(val)) {
                throw new IOException("Non-finite centroid value at index " + idx + ": " + val);
            }
            target[idx] = val;
        }
    }

    /**
     * Writes dense {@code k x vocabSize} centroids to {@code centroidsFile} in {@code clusterId\tidx:val,...} format.
     */
    public static void writeCentroidsDense(Path centroidsFile,
                                           Configuration conf,
                                           double[][] centroids) throws IOException {
        Objects.requireNonNull(centroidsFile, "centroidsFile must not be null");
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(centroids, "centroids must not be null");

        writeCentroidLines(centroidsFile, conf, centroids.length, c -> formatDenseVector(centroids[c]));
    }

    /**
     * Writes sparse centroid vectors (indexed {@code 0..k-1}) without requiring {@code vocabSize}.
     */
    public static void writeCentroidsSparse(Path centroidsFile,
                                            Configuration conf,
                                            List<SparseVectorWritable> centroids) throws IOException {
        Objects.requireNonNull(centroidsFile, "centroidsFile must not be null");
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(centroids, "centroids must not be null");

        writeCentroidLines(centroidsFile, conf, centroids.size(), c -> formatSparseVector(centroids.get(c)));
    }

    private static void writeCentroidLines(Path centroidsFile,
                                           Configuration conf,
                                           int count,
                                           IntFunction<String> rowFormatter) throws IOException {
        FileSystem fs = FileSystem.get(centroidsFile.toUri(), conf);
        Path parent = centroidsFile.getParent();
        if (parent != null && !fs.exists(parent)) {
            fs.mkdirs(parent);
        }

        try (FSDataOutputStream out = fs.create(centroidsFile, true);
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8))) {
            for (int c = 0; c < count; c++) {
                writer.write(Integer.toString(c));
                writer.write('\t');
                writer.write(rowFormatter.apply(c));
                writer.newLine();
            }
        }
    }

    public static String formatDenseVector(double[] vec) {
        Objects.requireNonNull(vec, "vec must not be null");
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (int i = 0; i < vec.length; i++) {
            double v = vec[i];
            if (Math.abs(v) > SPARSE_EPSILON && !Double.isNaN(v) && !Double.isInfinite(v)) {
                if (!first) {
                    sb.append(',');
                }
                sb.append(i).append(':').append(v);
                first = false;
            }
        }
        return sb.toString();
    }

    public static String formatSparseVector(SparseVectorWritable vec) {
        Objects.requireNonNull(vec, "vec must not be null");
        int[] indices = vec.getIndices();
        float[] values = vec.getValues();
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (int i = 0; i < indices.length; i++) {
            float v = values[i];
            if (Math.abs(v) > SPARSE_EPSILON && !Float.isNaN(v) && !Float.isInfinite(v)) {
                if (!first) {
                    sb.append(',');
                }
                sb.append(indices[i]).append(':').append(v);
                first = false;
            }
        }
        return sb.toString();
    }

    /**
     * Finds the cluster ID maximizing cosine similarity {@code vec.dot(centroids[c])} and
     * records the clipped cosine distance {@code max(0.0, 1.0 - bestSim)} in {@code outBestDist[0]}.
     */
    public static int findNearestCluster(SparseVectorWritable vec,
                                         double[][] centroids,
                                         double[] outBestDist) {
        double bestSim = Double.NEGATIVE_INFINITY;
        int bestK = 0;
        for (int c = 0; c < centroids.length; c++) {
            double sim = vec.dot(centroids[c]);
            if (sim > bestSim) {
                bestSim = sim;
                bestK = c;
            }
        }
        if (outBestDist != null && outBestDist.length > 0) {
            outBestDist[0] = Math.max(0.0, 1.0 - bestSim);
        }
        return bestK;
    }

    public static void accumulateSparseIntoDense(SparseVectorWritable vec, double[] dense) {
        int[] indices = vec.getIndices();
        float[] values = vec.getValues();
        for (int i = 0; i < indices.length; i++) {
            int idx = indices[i];
            if (idx >= 0 && idx < dense.length) {
                dense[idx] += values[i];
            }
        }
    }

    static double[] allocateSumBuffer(Configuration conf) {
        int vocabSize = conf.getInt(CONF_VOCAB_SIZE, 0);
        if (vocabSize <= 0) {
            throw new IllegalArgumentException(CONF_VOCAB_SIZE + " must be > 0, got " + vocabSize);
        }
        return new double[vocabSize];
    }

    static long sumPartialVectors(Iterable<com.duckmeans.model.ClusterPartialSumWritable> values,
                                  double[] sumBuffer) {
        long totalCount = 0L;
        Arrays.fill(sumBuffer, 0.0);
        for (com.duckmeans.model.ClusterPartialSumWritable partial : values) {
            totalCount += partial.getCount();
            accumulateSparseIntoDense(partial.getSumVector(), sumBuffer);
        }
        return totalCount;
    }

    public static SparseVectorWritable denseToSparse(double[] dense) {
        int nnz = 0;
        for (double v : dense) {
            if ((float) v != 0.0f) {
                nnz++;
            }
        }
        if (nnz == 0) {
            return new SparseVectorWritable();
        }
        int[] indices = new int[nnz];
        float[] values = new float[nnz];
        int pos = 0;
        for (int i = 0; i < dense.length; i++) {
            float fv = (float) dense[i];
            if (fv != 0.0f) {
                indices[pos] = i;
                values[pos] = fv;
                pos++;
            }
        }
        return new SparseVectorWritable(indices, values);
    }

    public static double dot(double[] a, double[] b) {
        Objects.requireNonNull(a, "a must not be null");
        Objects.requireNonNull(b, "b must not be null");
        if (a.length != b.length) {
            throw new IllegalArgumentException("Vector length mismatch: " + a.length + " vs " + b.length);
        }
        double sum = 0.0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }

    public static double norm2(double[] vec) {
        double sumSq = 0.0;
        for (double v : vec) {
            sumSq += v * v;
        }
        return Math.sqrt(sumSq);
    }

    public static boolean l2Normalize(double[] vec) {
        double norm = norm2(vec);
        if (norm <= 0.0 || Double.isNaN(norm) || Double.isInfinite(norm)) {
            return false;
        }
        for (int i = 0; i < vec.length; i++) {
            vec[i] /= norm;
        }
        return true;
    }

    public static double cosineDistance(double[] a, double[] b) {
        if (norm2(a) == 0.0 && norm2(b) == 0.0) {
            return 0.0;
        }
        return Math.max(0.0, 1.0 - dot(a, b));
    }

    private static void validateDimensions(int k, int vocabSize) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be > 0, got " + k);
        }
        if (vocabSize <= 0) {
            throw new IllegalArgumentException("vocabSize must be > 0, got " + vocabSize);
        }
    }
}
