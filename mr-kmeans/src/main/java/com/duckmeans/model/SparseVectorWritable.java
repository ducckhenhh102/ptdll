package com.duckmeans.model;

import org.apache.hadoop.io.Writable;
import org.apache.hadoop.io.WritableUtils;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * Compact Hadoop {@link Writable} representing a sparse L2-ready TF-IDF or centroid vector.
 *
 * <p>Stores strictly ascending non-negative {@code indices} and corresponding {@code values},
 * serialized using variable-length integer delta encoding ({@link WritableUtils#writeVInt})
 * to reduce HDFS {@code SequenceFile} footprint and MapReduce shuffle traffic.
 */
public class SparseVectorWritable implements Writable {

    private static final int[] EMPTY_INTS = new int[0];
    private static final float[] EMPTY_FLOATS = new float[0];

    // Hai mảng song song biểu diễn vector thưa:
    // indices[] lưu chỉ số từ (termId) theo thứ tự tăng dần chặt, values[] lưu trọng số TF-IDF khác 0 tương ứng.
    private int[] indices;
    private float[] values;

    public SparseVectorWritable() {
        this.indices = EMPTY_INTS;
        this.values = EMPTY_FLOATS;
    }

    public SparseVectorWritable(int[] indices, float[] values) {
        if (indices == null || values == null) {
            throw new IllegalArgumentException("indices and values must not be null");
        }
        if (indices.length != values.length) {
            throw new IllegalArgumentException(
                    "indices length (" + indices.length + ") != values length (" + values.length + ")");
        }
        if (indices.length == 0) {
            this.indices = EMPTY_INTS;
            this.values = EMPTY_FLOATS;
            return;
        }

        int[] copiedIndices = Arrays.copyOf(indices, indices.length);
        float[] copiedValues = Arrays.copyOf(values, values.length);

        boolean strictlySorted = true;
        for (int i = 0; i < copiedIndices.length; i++) {
            if (copiedIndices[i] < 0) {
                throw new IllegalArgumentException("Negative index: " + copiedIndices[i]);
            }
            if (i > 0 && copiedIndices[i] <= copiedIndices[i - 1]) {
                strictlySorted = false;
            }
        }

        if (!strictlySorted) {
            sortPairs(copiedIndices, copiedValues);
        }

        this.indices = copiedIndices;
        this.values = copiedValues;
    }

    private static void sortPairs(int[] idx, float[] val) {
        Integer[] order = new Integer[idx.length];
        for (int i = 0; i < idx.length; i++) {
            order[i] = i;
        }
        Arrays.sort(order, (a, b) -> Integer.compare(idx[a], idx[b]));

        int[] sortedIdx = new int[idx.length];
        float[] sortedVal = new float[val.length];
        for (int i = 0; i < order.length; i++) {
            int pos = order[i];
            sortedIdx[i] = idx[pos];
            sortedVal[i] = val[pos];
            if (i > 0 && sortedIdx[i] == sortedIdx[i - 1]) {
                throw new IllegalArgumentException("Duplicate index: " + sortedIdx[i]);
            }
        }
        System.arraycopy(sortedIdx, 0, idx, 0, idx.length);
        System.arraycopy(sortedVal, 0, val, 0, val.length);
    }

    public int[] getIndices() {
        return indices;
    }

    public float[] getValues() {
        return values;
    }

    public int size() {
        return indices.length;
    }

    /**
     * Computes the dot product against a dense double vector (e.g. a cached centroid row).
     */
    // Tính tích vô hướng giữa vector thưa (tài liệu) và vector đặc (tâm cụm): chỉ duyệt O(nnz) chiều khác 0.
    // Vì cả hai vector đã chuẩn hóa L2 (độ dài = 1), tích vô hướng chính là độ tương đồng Cosine (cos).
    public double dot(double[] dense) {
        if (dense == null) {
            throw new IllegalArgumentException("dense vector must not be null");
        }
        double sum = 0.0;
        for (int i = 0; i < indices.length; i++) {
            int idx = indices[i];
            if (idx < dense.length) {
                sum += (double) values[i] * dense[idx];
            }
        }
        return sum;
    }

    /**
     * Computes the dot product with another sorted sparse vector in O(nnzA + nnzB).
     */
    // Tích vô hướng 2 vector thưa bằng kỹ thuật 2 con trỏ (tương tự bước trộn của Merge Sort).
    public double dot(SparseVectorWritable other) {
        if (other == null) {
            throw new IllegalArgumentException("other vector must not be null");
        }
        int i = 0;
        int j = 0;
        double sum = 0.0;
        int[] otherIdx = other.indices;
        float[] otherVal = other.values;
        while (i < indices.length && j < otherIdx.length) {
            int a = indices[i];
            int b = otherIdx[j];
            if (a == b) {
                sum += (double) values[i] * (double) otherVal[j];
                i++;
                j++;
            } else if (a < b) {
                i++;
            } else {
                j++;
            }
        }
        return sum;
    }

    /**
     * Returns the Euclidean (L2) norm of this vector.
     */
    public double norm2() {
        double sumSq = 0.0;
        for (float v : values) {
            double dv = v;
            sumSq += dv * dv;
        }
        return Math.sqrt(sumSq);
    }

    /**
     * Normalizes values in-place to unit L2 norm; leaves zero-norm or empty vectors untouched.
     */
    // Chuẩn hóa L2 tại chỗ: chia từng phần tử cho căn bậc hai tổng bình phương để ||v||_2 = 1 (nằm trên siêu cầu đơn vị).
    public void l2Normalize() {
        double norm = norm2();
        if (norm <= 0.0 || Double.isNaN(norm) || Double.isInfinite(norm)) {
            return;
        }
        for (int i = 0; i < values.length; i++) {
            values[i] = (float) (values[i] / norm);
        }
    }

    // Tuần tự hóa nhị phân Hadoop Writable:
    // Ghi VInt(số chiều), sau đó với mỗi chiều ghi hiệu số delta = (idx - prev) bằng VInt (1-2 byte) xen kẽ float (4 byte).
    // Cách nén delta+VInt giúp 335.443 vector 15.000 chiều chỉ nặng 62,62 MiB thay vì hàng chục GB.
    @Override
    public void write(DataOutput out) throws IOException {
        WritableUtils.writeVInt(out, indices.length);
        int prev = 0;
        for (int i = 0; i < indices.length; i++) {
            int idx = indices[i];
            WritableUtils.writeVInt(out, idx - prev);
            prev = idx;
            out.writeFloat(values[i]);
        }
    }

    // Giải tuần tự hóa: đọc ngược lại số chiều và cộng dồn từng delta để khôi phục đúng mảng indices[] ban đầu.
    @Override
    public void readFields(DataInput in) throws IOException {
        int len = WritableUtils.readVInt(in);
        if (len < 0) {
            throw new IOException("Negative sparse vector length: " + len);
        }
        if (len == 0) {
            this.indices = EMPTY_INTS;
            this.values = EMPTY_FLOATS;
            return;
        }
        int[] newIndices = new int[len];
        float[] newValues = new float[len];
        int prev = 0;
        for (int i = 0; i < len; i++) {
            int delta = WritableUtils.readVInt(in);
            if (delta < 0 || (i > 0 && delta == 0)) {
                throw new IOException("Invalid index delta in sparse vector: " + delta);
            }
            prev += delta;
            newIndices[i] = prev;
            newValues[i] = in.readFloat();
        }
        this.indices = newIndices;
        this.values = newValues;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SparseVectorWritable)) {
            return false;
        }
        SparseVectorWritable that = (SparseVectorWritable) o;
        return Arrays.equals(indices, that.indices) && Arrays.equals(values, that.values);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(indices) + Arrays.hashCode(values);
    }

    @Override
    public String toString() {
        return "SparseVectorWritable{nnz=" + indices.length + "}";
    }
}
