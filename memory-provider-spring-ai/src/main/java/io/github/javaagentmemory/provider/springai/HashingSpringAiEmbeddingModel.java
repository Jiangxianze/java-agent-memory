package io.github.javaagentmemory.provider.springai;

import io.github.javaagentmemory.core.port.EmbeddingProvider;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

public final class HashingSpringAiEmbeddingModel implements EmbeddingModel {
    private final EmbeddingProvider delegate;

    public HashingSpringAiEmbeddingModel(EmbeddingProvider delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate is required");
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        AtomicInteger index = new AtomicInteger();
        List<Embedding> embeddings = request.getInstructions().stream()
                .map(delegate::embed)
                .map(vector -> new Embedding(vector, index.getAndIncrement()))
                .toList();
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        return delegate.embed(Objects.requireNonNull(document.getText(), "Document text is required"));
    }

    @Override
    public int dimensions() {
        return delegate.dimensions();
    }
}
