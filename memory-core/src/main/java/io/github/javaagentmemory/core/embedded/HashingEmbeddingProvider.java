package io.github.javaagentmemory.core.embedded;

import io.github.javaagentmemory.core.port.EmbeddingProvider;
import io.github.javaagentmemory.core.util.TextSignals;

import java.util.Set;

public final class HashingEmbeddingProvider implements EmbeddingProvider {
    public static final int DEFAULT_DIMENSIONS = 384;

    private final int dimensions;

    public HashingEmbeddingProvider() {
        this(DEFAULT_DIMENSIONS);
    }

    public HashingEmbeddingProvider(int dimensions) {
        if (dimensions < 32) {
            throw new IllegalArgumentException("dimensions must be at least 32");
        }
        this.dimensions = dimensions;
    }

    @Override
    public float[] embed(String text) {
        float[] vector = new float[dimensions];
        Set<String> tokens = TextSignals.tokens(text);
        for (String token : tokens) {
            long hash = fnv1a64(token);
            int index = Math.floorMod((int) hash, dimensions);
            float sign = ((hash >>> 32) & 1L) == 0 ? 1.0f : -1.0f;
            vector[index] += sign;
        }
        normalize(vector);
        return vector;
    }

    @Override
    public int dimensions() {
        return dimensions;
    }

    private static long fnv1a64(String value) {
        long hash = 0xcbf29ce484222325L;
        for (int codePoint : value.codePoints().toArray()) {
            hash ^= codePoint;
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    private static void normalize(float[] vector) {
        double sum = 0;
        for (float value : vector) {
            sum += value * value;
        }
        if (sum == 0) {
            return;
        }
        double norm = Math.sqrt(sum);
        for (int index = 0; index < vector.length; index++) {
            vector[index] = (float) (vector[index] / norm);
        }
    }
}
