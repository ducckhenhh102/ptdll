package com.duckmeans.kmeans;

import com.duckmeans.model.ClusterPartialSumWritable;
import com.duckmeans.model.SparseVectorWritable;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.mapreduce.Reducer;

import java.io.IOException;

/**
 * Combiner for Spherical K-Means ({@code combiner} mode).
 * Aggregates {@link ClusterPartialSumWritable} values per cluster key into a single sparse partial sum.
 */
public class KMeansCombiner
        extends Reducer<IntWritable, ClusterPartialSumWritable, IntWritable, ClusterPartialSumWritable> {

    private double[] sumBuffer;
    private final ClusterPartialSumWritable outPartial = new ClusterPartialSumWritable();

    @Override
    protected void setup(Context context) {
        this.sumBuffer = CentroidIO.allocateSumBuffer(context.getConfiguration());
    }

    // Standard Combiner (chế độ combiner): Hadoop gọi sau bước spill/sort cục bộ trên máy Mapper
    // để gộp nhiều ClusterPartialSumWritable cùng clusterId thành 1 tổng vector thưa trước khi đẩy qua mạng Shuffle.
    @Override
    protected void reduce(IntWritable clusterId, Iterable<ClusterPartialSumWritable> values, Context context)
            throws IOException, InterruptedException {
        long totalCount = CentroidIO.sumPartialVectors(values, sumBuffer);

        if (totalCount > 0L) {
            SparseVectorWritable sparseSum = CentroidIO.denseToSparse(sumBuffer);
            outPartial.set(totalCount, sparseSum);
            context.write(clusterId, outPartial);
        }
    }
}
