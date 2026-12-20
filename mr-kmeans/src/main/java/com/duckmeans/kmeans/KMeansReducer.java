package com.duckmeans.kmeans;

import com.duckmeans.model.ClusterPartialSumWritable;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Reducer;

import java.io.IOException;

/**
 * Reducer for Spherical K-Means: sums partial sums into a dense centroid vector,
 * divides by {@code totalCount}, L2-normalizes, and writes {@code clusterId\tidx:val,...}.
 */
public class KMeansReducer extends Reducer<IntWritable, ClusterPartialSumWritable, IntWritable, Text> {

    private double[] sumBuffer;
    private final Text outText = new Text();

    @Override
    protected void setup(Context context) {
        this.sumBuffer = CentroidIO.allocateSumBuffer(context.getConfiguration());
    }

    // Reducer cập nhật tâm cụm mới cho Spherical K-Means:
    // 1) Cộng mọi tổng cục bộ (từ tất cả Mapper/Combiner) cùng clusterId vào sumBuffer.
    // 2) Chia cho totalCount để lấy vector trung bình, sau đó chuẩn hóa L2 về lại siêu cầu đơn vị (||c||_2 = 1).
    @Override
    protected void reduce(IntWritable clusterId, Iterable<ClusterPartialSumWritable> values, Context context)
            throws IOException, InterruptedException {
        long totalCount = CentroidIO.sumPartialVectors(values, sumBuffer);

        if (totalCount <= 0L) {
            return;
        }

        for (int i = 0; i < sumBuffer.length; i++) {
            sumBuffer[i] /= (double) totalCount;
        }

        if (!CentroidIO.l2Normalize(sumBuffer)) {
            return;
        }

        // Xuất dạng văn bản thưa: clusterId\tidx1:val1,idx2:val2,...
        outText.set(CentroidIO.formatDenseVector(sumBuffer));
        context.write(clusterId, outText);
    }
}
