package com.duckmeans.kmeans;

import com.duckmeans.model.ClusterPartialSumWritable;
import com.duckmeans.model.SparseVectorWritable;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.mapreduce.Mapper;

import java.io.IOException;

/**
 * In-Mapper Combining Spherical K-Means mapper.
 * Accumulates partial sums in dense {@code double[K][V]} and {@code long[K]} arrays in memory
 * and flushes at most {@code K} {@link ClusterPartialSumWritable} records in {@link #cleanup}.
 */
public class KMeansInMapper extends Mapper<IntWritable, SparseVectorWritable, IntWritable, ClusterPartialSumWritable> {

    private int k;
    private int vocabSize;
    private double[][] centroids;
    private double[][] localSums;
    private long[] localCounts;

    private final IntWritable outClusterId = new IntWritable();
    private final ClusterPartialSumWritable outPartial = new ClusterPartialSumWritable();
    private final double[] bestDistScratch = new double[1];

    @Override
    protected void setup(Context context) throws IOException {
        Configuration conf = context.getConfiguration();
        this.k = conf.getInt(CentroidIO.CONF_K, 0);
        this.vocabSize = conf.getInt(CentroidIO.CONF_VOCAB_SIZE, 0);
        this.centroids = CentroidIO.loadCentroidsFromContext(context, k, vocabSize);
        this.localSums = new double[k][vocabSize];
        this.localCounts = new long[k];
    }

    @Override
    protected void map(IntWritable docId, SparseVectorWritable vec, Context context) {
        int bestK = CentroidIO.findNearestCluster(vec, centroids, bestDistScratch);
        long sseScaled = Math.round(bestDistScratch[0] * 1_000_000L);

        context.getCounter(KMeansCounters.DOCS_PROCESSED).increment(1L);
        context.getCounter(KMeansCounters.SSE_SCALED).increment(sseScaled);

        localCounts[bestK]++;
        CentroidIO.accumulateSparseIntoDense(vec, localSums[bestK]);
    }

    @Override
    protected void cleanup(Context context) throws IOException, InterruptedException {
        for (int c = 0; c < k; c++) {
            if (localCounts[c] > 0L) {
                SparseVectorWritable sparseSum = CentroidIO.denseToSparse(localSums[c]);
                outClusterId.set(c);
                outPartial.set(localCounts[c], sparseSum);
                context.write(outClusterId, outPartial);
            }
        }
    }
}
