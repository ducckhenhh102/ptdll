package com.duckmeans.kmeans;

import com.duckmeans.model.ClusterPartialSumWritable;
import com.duckmeans.model.SparseVectorWritable;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.mapreduce.Mapper;

import java.io.IOException;

/**
 * Basic Spherical K-Means mapper (used by both {@code basic} and {@code combiner} modes).
 * Emits {@code (bestClusterId, ClusterPartialSumWritable(1, docVector))} per document.
 */
public class KMeansBasicMapper extends Mapper<IntWritable, SparseVectorWritable, IntWritable, ClusterPartialSumWritable> {

    private double[][] centroids;
    private final IntWritable outClusterId = new IntWritable();
    private final ClusterPartialSumWritable outPartial = new ClusterPartialSumWritable();
    private final double[] bestDistScratch = new double[1];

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
        long sseScaled = Math.round(bestDistScratch[0] * 1_000_000L);

        context.getCounter(KMeansCounters.DOCS_PROCESSED).increment(1L);
        context.getCounter(KMeansCounters.SSE_SCALED).increment(sseScaled);

        outClusterId.set(bestK);
        outPartial.set(1L, vec);
        context.write(outClusterId, outPartial);
    }
}
