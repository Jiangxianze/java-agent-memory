package io.github.javaagentmemory.core.port;

public interface EmbeddingProvider {
    float[] embed(String text);

    int dimensions();
}
