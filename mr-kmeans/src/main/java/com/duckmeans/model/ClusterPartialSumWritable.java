package com.duckmeans.model;

import org.apache.hadoop.io.Writable;
import org.apache.hadoop.io.WritableUtils;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Objects;

/**
 * Hadoop {@link Writable} carrying a partial cluster sum {@code (count, sumVector)} emitted by
 * mappers and combiners during iterative Spherical K-Means.
 */
public class ClusterPartialSumWritable implements Writable {

    private long count;
    private SparseVectorWritable sumVector;

    public ClusterPartialSumWritable() {
        this.count = 0L;
        this.sumVector = new SparseVectorWritable();
    }

    public ClusterPartialSumWritable(long count, SparseVectorWritable sumVector) {
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0, got: " + count);
        }
        this.count = count;
        this.sumVector = sumVector != null ? sumVector : new SparseVectorWritable();
    }

    public long getCount() {
        return count;
    }

    public SparseVectorWritable getSumVector() {
        return sumVector;
    }

    public void set(long count, SparseVectorWritable sumVector) {
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0, got: " + count);
        }
        this.count = count;
        this.sumVector = sumVector != null ? sumVector : new SparseVectorWritable();
    }

    @Override
    public void write(DataOutput out) throws IOException {
        WritableUtils.writeVLong(out, count);
        sumVector.write(out);
    }

    @Override
    public void readFields(DataInput in) throws IOException {
        long decodedCount = WritableUtils.readVLong(in);
        if (decodedCount < 0) {
            throw new IOException("Negative partial sum count: " + decodedCount);
        }
        this.count = decodedCount;
        if (this.sumVector == null) {
            this.sumVector = new SparseVectorWritable();
        }
        this.sumVector.readFields(in);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ClusterPartialSumWritable)) {
            return false;
        }
        ClusterPartialSumWritable that = (ClusterPartialSumWritable) o;
        return count == that.count && Objects.equals(sumVector, that.sumVector);
    }

    @Override
    public int hashCode() {
        return Objects.hash(count, sumVector);
    }

    @Override
    public String toString() {
        return "ClusterPartialSumWritable{count=" + count + ", sumVector=" + sumVector + "}";
    }
}
