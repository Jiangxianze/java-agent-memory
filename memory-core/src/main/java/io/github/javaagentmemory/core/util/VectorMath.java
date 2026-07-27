package io.github.javaagentmemory.core.util;

public final class VectorMath {
    private VectorMath() {
    }

    public static double cosine(float[] left, float[] right) {
        if (left.length != right.length) {
            throw new IllegalArgumentException("Vector dimensions do not match");
        }
        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int index = 0; index < left.length; index++) {
            dot += left[index] * right[index];
            leftNorm += left[index] * left[index];
            rightNorm += right[index] * right[index];
        }
        if (leftNorm == 0 || rightNorm == 0) {
            return 0;
        }
        return Math.max(0, Math.min(1, dot / Math.sqrt(leftNorm * rightNorm)));
    }
}
