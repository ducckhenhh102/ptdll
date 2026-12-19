package com.duckmeans.model;

import org.apache.hadoop.io.DataInputBuffer;
import org.apache.hadoop.io.DataOutputBuffer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class WritableTest {

    @Test
    void sparseVectorRoundTripsNormalAndEmptyVectorsWithReuse() throws Exception {
        SparseVectorWritable original = new SparseVectorWritable(
                new int[]{2, 15, 1024, 14999},
                new float[]{0.5f, 1.25f, 0.75f, 2.0f}
        );
        SparseVectorWritable empty = new SparseVectorWritable(new int[0], new float[0]);

        DataOutputBuffer out = new DataOutputBuffer();
        original.write(out);
        empty.write(out);

        DataInputBuffer in = new DataInputBuffer();
        in.reset(out.getData(), out.getLength());

        SparseVectorWritable decoded = new SparseVectorWritable();
        decoded.readFields(in);
        assertArrayEquals(new int[]{2, 15, 1024, 14999}, decoded.getIndices());
        assertArrayEquals(new float[]{0.5f, 1.25f, 0.75f, 2.0f}, decoded.getValues(), 1e-6f);

        // Reuse the same Writable instance to read an empty vector
        decoded.readFields(in);
        assertEquals(0, decoded.getIndices().length);
        assertEquals(0, decoded.getValues().length);
    }

    @Test
    void l2NormalizeDotAndNorm2WorkAndHandleZeroVectorsSafely() {
        SparseVectorWritable v1 = new SparseVectorWritable(
                new int[]{1, 4, 9},
                new float[]{3.0f, 4.0f, 0.0f}
        );
        assertEquals(5.0, v1.norm2(), 1e-5);

        v1.l2Normalize();
        assertEquals(1.0, v1.norm2(), 1e-5);
        assertEquals(0.6f, v1.getValues()[0], 1e-5f);
        assertEquals(0.8f, v1.getValues()[1], 1e-5f);

        SparseVectorWritable v2 = new SparseVectorWritable(
                new int[]{1, 5, 9},
                new float[]{0.5f, 2.0f, 1.5f}
        );
        assertEquals(0.6 * 0.5, v1.dot(v2), 1e-5);

        double[] dense = new double[12];
        dense[1] = 2.0;
        dense[4] = 3.0;
        dense[7] = 10.0;
        assertEquals(0.6 * 2.0 + 0.8 * 3.0, v1.dot(dense), 1e-5);

        // Zero-norm and empty vectors must not produce NaN on l2Normalize()
        SparseVectorWritable zeroVec = new SparseVectorWritable(new int[]{0, 3}, new float[]{0.0f, 0.0f});
        zeroVec.l2Normalize();
        assertEquals(0.0, zeroVec.norm2(), 1e-9);
        assertFalse(Float.isNaN(zeroVec.getValues()[0]));
        assertFalse(Float.isNaN(zeroVec.getValues()[1]));

        SparseVectorWritable emptyVec = new SparseVectorWritable();
        emptyVec.l2Normalize();
        assertEquals(0.0, emptyVec.norm2(), 1e-9);
        assertEquals(0, emptyVec.getIndices().length);
    }

    @Test
    void clusterPartialSumRoundTripsCountAndSumVector() throws Exception {
        SparseVectorWritable sumVec = new SparseVectorWritable(
                new int[]{0, 42, 777},
                new float[]{1.5f, 2.25f, 3.75f}
        );
        ClusterPartialSumWritable original = new ClusterPartialSumWritable(42500L, sumVec);

        DataOutputBuffer out = new DataOutputBuffer();
        original.write(out);

        DataInputBuffer in = new DataInputBuffer();
        in.reset(out.getData(), out.getLength());

        ClusterPartialSumWritable decoded = new ClusterPartialSumWritable();
        decoded.readFields(in);

        assertEquals(42500L, decoded.getCount());
        assertArrayEquals(new int[]{0, 42, 777}, decoded.getSumVector().getIndices());
        assertArrayEquals(new float[]{1.5f, 2.25f, 3.75f}, decoded.getSumVector().getValues(), 1e-6f);
    }
}
