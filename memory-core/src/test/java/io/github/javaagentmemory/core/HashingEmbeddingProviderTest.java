package io.github.javaagentmemory.core;

import io.github.javaagentmemory.core.embedded.HashingEmbeddingProvider;
import io.github.javaagentmemory.core.util.VectorMath;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HashingEmbeddingProviderTest {
    @Test
    void isDeterministicAndWorksWithChineseText() {
        HashingEmbeddingProvider provider = new HashingEmbeddingProvider(128);

        float[] first = provider.embed("用户喜欢深色模式");
        float[] second = provider.embed("用户喜欢深色模式");
        float[] unrelated = provider.embed("Tomorrow will be sunny");

        assertThat(first).containsExactly(second);
        assertThat(VectorMath.cosine(first, second)).isEqualTo(1.0);
        assertThat(VectorMath.cosine(first, unrelated)).isLessThan(1.0);
    }
}
