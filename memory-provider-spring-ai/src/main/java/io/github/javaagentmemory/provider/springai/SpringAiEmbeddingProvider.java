package io.github.javaagentmemory.provider.springai;

import io.github.javaagentmemory.core.port.EmbeddingProvider;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.Objects;

public final class SpringAiEmbeddingProvider implements EmbeddingProvider {
    private final EmbeddingModel embeddingModel;

    public SpringAiEmbeddingProvider(EmbeddingModel embeddingModel) {
        this.embeddingModel = Objects.requireNonNull(embeddingModel, "embeddingModel is required");
    }

    @Override
    public float[] embed(String text) {
        return embeddingModel.embed(text);
    }

    @Override
    public int dimensions() {
        return embeddingModel.dimensions();
    }
}
