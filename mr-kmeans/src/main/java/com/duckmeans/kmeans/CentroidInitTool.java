package com.duckmeans.kmeans;

import com.duckmeans.model.SparseVectorWritable;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.SequenceFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;

/**
 * Stage 3 centroid initializer supporting {@code random} and Spherical {@code kmeans++}
 * seeding over reservoir-sampled document vectors from Stage 2b {@code SequenceFile} output.
 */
public final class CentroidInitTool {

    public static final int DEFAULT_SAMPLE_CAP = 10_000;
    public static final long DEFAULT_SEED = 2026L;

    private CentroidInitTool() {
    }

    /**
     * Samples up to {@code sampleCap} vectors from {@code vectorsDir} and writes {@code k}
     * L2-normalized initial centroids to {@code outCentroidsFile}.
     */
    public static void initCentroids(Configuration conf,
                                     Path vectorsDir,
                                     Path outCentroidsFile,
                                     int k,
                                     String initMethod,
                                     int sampleCap,
                                     long seed) throws IOException {
        Objects.requireNonNull(conf, "conf must not be null");
        Objects.requireNonNull(vectorsDir, "vectorsDir must not be null");
        Objects.requireNonNull(outCentroidsFile, "outCentroidsFile must not be null");
        Objects.requireNonNull(initMethod, "initMethod must not be null");
        if (k <= 0) {
            throw new IllegalArgumentException("k must be > 0, got " + k);
        }
        if (sampleCap <= 0) {
            throw new IllegalArgumentException("sampleCap must be > 0, got " + sampleCap);
        }

        String method = initMethod.trim().toLowerCase(Locale.ROOT);
        if (!"random".equals(method) && !"kmeans++".equals(method)) {
            throw new IllegalArgumentException("Unsupported initMethod: " + initMethod + " (expected random or kmeans++)");
        }

        Random rng = new Random(seed);
        List<SparseVectorWritable> sample = reservoirSample(conf, vectorsDir, sampleCap, rng);
        if (sample.isEmpty()) {
            throw new IOException("No vectors found in " + vectorsDir);
        }

        List<SparseVectorWritable> centroids = "random".equals(method)
                ? selectRandom(sample, k, rng)
                : selectKMeansPlusPlus(sample, k, rng);

        CentroidIO.writeCentroidsSparse(outCentroidsFile, conf, centroids);
    }

    private static List<SparseVectorWritable> reservoirSample(Configuration conf,
                                                            Path vectorsDir,
                                                            int sampleCap,
                                                            Random rng) throws IOException {
        FileSystem fs = FileSystem.get(vectorsDir.toUri(), conf);
        FileStatus[] statuses = fs.listStatus(vectorsDir);
        if (statuses == null || statuses.length == 0) {
            return new ArrayList<>();
        }
        Arrays.sort(statuses, Comparator.comparing(s -> s.getPath().getName()));

        List<SparseVectorWritable> reservoir = new ArrayList<>(Math.min(sampleCap, 1024));
        IntWritable key = new IntWritable();
        SparseVectorWritable value = new SparseVectorWritable();
        long seen = 0L;

        for (FileStatus status : statuses) {
            String name = status.getPath().getName();
            if (!status.isFile() || name.startsWith("_") || name.startsWith(".")) {
                continue;
            }
            try (SequenceFile.Reader reader = new SequenceFile.Reader(conf, SequenceFile.Reader.file(status.getPath()))) {
                while (reader.next(key, value)) {
                    if (value.size() == 0) {
                        continue;
                    }
                    if (seen < sampleCap) {
                        reservoir.add(copyNormalized(value));
                    } else {
                        long idx = nextLong(rng, seen + 1L);
                        if (idx < sampleCap) {
                            reservoir.set((int) idx, copyNormalized(value));
                        }
                    }
                    seen++;
                }
            }
        }
        return reservoir;
    }

    private static List<SparseVectorWritable> selectRandom(List<SparseVectorWritable> sample, int k, Random rng) {
        int n = sample.size();
        int[] pool = new int[n];
        for (int i = 0; i < n; i++) {
            pool[i] = i;
        }
        for (int i = 0; i < Math.min(k, n); i++) {
            int j = i + rng.nextInt(n - i);
            int tmp = pool[i];
            pool[i] = pool[j];
            pool[j] = tmp;
        }

        List<SparseVectorWritable> chosen = new ArrayList<>(k);
        for (int c = 0; c < k; c++) {
            int idx = (c < n) ? pool[c] : rng.nextInt(n);
            chosen.add(sample.get(idx));
        }
        return chosen;
    }

    // Biến thể khởi tạo Spherical K-Means++ chạy trên mẫu tối đa 10.000 vector (sampleCap):
    // - Chọn tâm đầu tiên ngẫu nhiên, sau đó cập nhật khoảng cách cosine nhỏ nhất d_cos(x, C) = min(1 - x·c).
    // - Ở mỗi bước tiếp theo, lấy mẫu tâm mới với xác suất tỷ lệ theo d_cos^2 (lưu ý học thuật: khác chuẩn Euclid
    //   Arthur & Vassilvitskii 2007 vốn tuyến tính theo d_cos vì ||x - c||_2^2 = 2 * d_cos trên mặt cầu đơn vị).
    private static List<SparseVectorWritable> selectKMeansPlusPlus(List<SparseVectorWritable> sample,
                                                                   int k,
                                                                   Random rng) {
        int n = sample.size();
        List<SparseVectorWritable> chosen = new ArrayList<>(k);
        boolean[] used = new boolean[n];
        double[] minDist = new double[n];
        Arrays.fill(minDist, Double.POSITIVE_INFINITY);

        int firstIdx = rng.nextInt(n);
        used[firstIdx] = true;
        SparseVectorWritable firstVec = sample.get(firstIdx);
        chosen.add(firstVec);
        updateMinCosineDistances(sample, firstVec, minDist);

        double[] weights = new double[n];
        for (int c = 1; c < k; c++) {
            double weightSum = 0.0;
            for (int i = 0; i < n; i++) {
                if (used[i]) {
                    weights[i] = 0.0;
                } else {
                    // Trọng số lấy mẫu tỷ lệ theo bình phương khoảng cách cosine (d_cos^2)
                    double d = minDist[i];
                    double w = d * d;
                    weights[i] = w;
                    weightSum += w;
                }
            }

            int nextIdx;
            if (weightSum > 0.0) {
                double target = rng.nextDouble() * weightSum;
                double cumulative = 0.0;
                nextIdx = -1;
                for (int i = 0; i < n; i++) {
                    if (weights[i] <= 0.0) {
                        continue;
                    }
                    cumulative += weights[i];
                    if (cumulative >= target) {
                        nextIdx = i;
                        break;
                    }
                }
                if (nextIdx < 0) {
                    nextIdx = pickFallbackIndex(used, rng);
                }
            } else {
                nextIdx = pickFallbackIndex(used, rng);
            }

            used[nextIdx] = true;
            SparseVectorWritable nextVec = sample.get(nextIdx);
            chosen.add(nextVec);
            if (c + 1 < k) {
                updateMinCosineDistances(sample, nextVec, minDist);
            }
        }
        return chosen;
    }

    private static void updateMinCosineDistances(List<SparseVectorWritable> sample,
                                                 SparseVectorWritable centroid,
                                                 double[] minDist) {
        for (int i = 0; i < sample.size(); i++) {
            double dist = Math.max(0.0, 1.0 - sample.get(i).dot(centroid));
            if (dist < minDist[i]) {
                minDist[i] = dist;
            }
        }
    }

    private static int pickFallbackIndex(boolean[] used, Random rng) {
        int unusedCount = 0;
        for (boolean u : used) {
            if (!u) {
                unusedCount++;
            }
        }
        if (unusedCount == 0) {
            return rng.nextInt(used.length);
        }
        int pick = rng.nextInt(unusedCount);
        int seenUnused = 0;
        for (int i = 0; i < used.length; i++) {
            if (!used[i]) {
                if (seenUnused == pick) {
                    return i;
                }
                seenUnused++;
            }
        }
        return rng.nextInt(used.length);
    }

    private static SparseVectorWritable copyNormalized(SparseVectorWritable src) {
        SparseVectorWritable copy = new SparseVectorWritable(src.getIndices(), src.getValues());
        copy.l2Normalize();
        return copy;
    }

    private static long nextLong(Random rng, long bound) {
        long r = rng.nextLong() >>> 1;
        long m = bound - 1L;
        if ((bound & m) == 0L) {
            return r & m;
        }
        long u = r;
        while (u - (r = u % bound) + m < 0L) {
            u = rng.nextLong() >>> 1;
        }
        return r;
    }
}
