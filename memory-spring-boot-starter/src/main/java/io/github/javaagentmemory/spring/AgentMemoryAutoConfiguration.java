package io.github.javaagentmemory.spring;

import io.github.javaagentmemory.core.AgentMemory;
import io.github.javaagentmemory.core.DefaultAgentMemory;
import io.github.javaagentmemory.core.MemoryEngineOptions;
import io.github.javaagentmemory.core.embedded.HashingEmbeddingProvider;
import io.github.javaagentmemory.core.embedded.HeuristicMemoryExtractor;
import io.github.javaagentmemory.core.embedded.InMemoryEntityGraphStore;
import io.github.javaagentmemory.core.embedded.InMemoryIdempotencyStore;
import io.github.javaagentmemory.core.embedded.InMemoryLongTermMemoryStore;
import io.github.javaagentmemory.core.embedded.InMemoryMemoryEventStore;
import io.github.javaagentmemory.core.embedded.InMemoryWorkingMemoryStore;
import io.github.javaagentmemory.core.port.EmbeddingProvider;
import io.github.javaagentmemory.core.port.EntityGraphStore;
import io.github.javaagentmemory.core.port.IdempotencyStore;
import io.github.javaagentmemory.core.port.LongTermMemoryStore;
import io.github.javaagentmemory.core.port.MemoryEventStore;
import io.github.javaagentmemory.core.port.MemoryExtractor;
import io.github.javaagentmemory.core.port.WorkingMemoryStore;
import io.github.javaagentmemory.provider.springai.SpringAiEmbeddingProvider;
import io.github.javaagentmemory.provider.springai.HashingSpringAiEmbeddingModel;
import io.github.javaagentmemory.provider.springai.SpringAiMemoryExtractor;
import io.github.javaagentmemory.store.milvus.MilvusLongTermMemoryStore;
import io.github.javaagentmemory.store.redis.RedisEntityGraphStore;
import io.github.javaagentmemory.store.redis.RedisIdempotencyStore;
import io.github.javaagentmemory.store.redis.RedisMemoryEventStore;
import io.github.javaagentmemory.store.redis.RedisWorkingMemoryStore;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

@AutoConfiguration
@AutoConfigureBefore(name = {
        "org.springframework.ai.vectorstore.milvus.autoconfigure.MilvusVectorStoreAutoConfiguration"
})
@EnableConfigurationProperties(AgentMemoryProperties.class)
public class AgentMemoryAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    MemoryEngineOptions memoryEngineOptions(AgentMemoryProperties properties) {
        AgentMemoryProperties.Retrieval retrieval = properties.getRetrieval();
        return new MemoryEngineOptions(
                retrieval.getSemanticWeight(),
                retrieval.getKeywordWeight(),
                retrieval.getEntityWeight(),
                retrieval.getRecencyWeight(),
                retrieval.getWorkingMemoryBoost(),
                retrieval.getCandidateMultiplier(),
                retrieval.getGraphCandidateLimit(),
                retrieval.getRecencyHalfLife(),
                retrieval.getIdempotencyTtl());
    }

    @Bean
    @ConditionalOnMissingBean
    EmbeddingProvider memoryEmbeddingProvider(
            AgentMemoryProperties properties,
            ObjectProvider<EmbeddingModel> embeddingModels
    ) {
        if (properties.getEmbedding() == AgentMemoryProperties.Embedding.SPRING_AI) {
            EmbeddingModel embeddingModel = embeddingModels.getIfAvailable();
            if (embeddingModel != null) {
                return new SpringAiEmbeddingProvider(embeddingModel);
            }
        }
        return new HashingEmbeddingProvider(properties.getHashingDimensions());
    }

    @Bean
    @ConditionalOnMissingBean(EmbeddingModel.class)
    EmbeddingModel hashingSpringAiEmbeddingModel(EmbeddingProvider embeddingProvider) {
        return new HashingSpringAiEmbeddingModel(embeddingProvider);
    }

    @Bean
    @ConditionalOnMissingBean
    MemoryExtractor memoryExtractor(
            AgentMemoryProperties properties,
            ObjectProvider<ChatModel> chatModels,
            JsonMapper jsonMapper
    ) {
        ChatModel chatModel = chatModels.getIfAvailable();
        if (properties.getExtractor() == AgentMemoryProperties.Extractor.SPRING_AI
                && chatModel != null) {
            return new SpringAiMemoryExtractor(chatModel, jsonMapper);
        }
        return new HeuristicMemoryExtractor();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean({
            WorkingMemoryStore.class,
            LongTermMemoryStore.class,
            MemoryEventStore.class,
            EntityGraphStore.class,
            IdempotencyStore.class,
            MemoryExtractor.class,
            EmbeddingProvider.class
    })
    AgentMemory agentMemory(
            WorkingMemoryStore workingMemoryStore,
            LongTermMemoryStore longTermMemoryStore,
            MemoryEventStore eventStore,
            EntityGraphStore entityGraphStore,
            IdempotencyStore idempotencyStore,
            MemoryExtractor extractor,
            EmbeddingProvider embeddingProvider,
            MemoryEngineOptions options
    ) {
        return new DefaultAgentMemory(
                workingMemoryStore,
                longTermMemoryStore,
                eventStore,
                entityGraphStore,
                idempotencyStore,
                extractor,
                embeddingProvider,
                options);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(
            prefix = "agent-memory",
            name = "mode",
            havingValue = "embedded",
            matchIfMissing = true)
    static class EmbeddedStoresConfiguration {
        @Bean
        @ConditionalOnMissingBean
        WorkingMemoryStore workingMemoryStore() {
            return new InMemoryWorkingMemoryStore();
        }

        @Bean
        @ConditionalOnMissingBean
        LongTermMemoryStore longTermMemoryStore(EmbeddingProvider embeddingProvider) {
            return new InMemoryLongTermMemoryStore(embeddingProvider);
        }

        @Bean
        @ConditionalOnMissingBean
        MemoryEventStore memoryEventStore() {
            return new InMemoryMemoryEventStore();
        }

        @Bean
        @ConditionalOnMissingBean
        EntityGraphStore entityGraphStore() {
            return new InMemoryEntityGraphStore();
        }

        @Bean
        @ConditionalOnMissingBean
        IdempotencyStore idempotencyStore() {
            return new InMemoryIdempotencyStore();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(StringRedisTemplate.class)
    @ConditionalOnProperty(prefix = "agent-memory", name = "mode", havingValue = "distributed")
    static class RedisStoresConfiguration {
        @Bean
        @ConditionalOnMissingBean
        WorkingMemoryStore workingMemoryStore(
                StringRedisTemplate redis,
                JsonMapper jsonMapper,
                AgentMemoryProperties properties
        ) {
            return new RedisWorkingMemoryStore(redis, jsonMapper, properties.getRedisPrefix());
        }

        @Bean
        @ConditionalOnMissingBean
        MemoryEventStore memoryEventStore(
                StringRedisTemplate redis,
                JsonMapper jsonMapper,
                AgentMemoryProperties properties
        ) {
            return new RedisMemoryEventStore(
                    redis,
                    jsonMapper,
                    properties.getRedisPrefix(),
                    java.time.Duration.ofDays(365));
        }

        @Bean
        @ConditionalOnMissingBean
        EntityGraphStore entityGraphStore(
                StringRedisTemplate redis,
                AgentMemoryProperties properties
        ) {
            return new RedisEntityGraphStore(redis, properties.getRedisPrefix());
        }

        @Bean
        @ConditionalOnMissingBean
        IdempotencyStore idempotencyStore(
                StringRedisTemplate redis,
                JsonMapper jsonMapper,
                AgentMemoryProperties properties
        ) {
            return new RedisIdempotencyStore(redis, jsonMapper, properties.getRedisPrefix());
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(VectorStore.class)
    @ConditionalOnBean(VectorStore.class)
    @ConditionalOnProperty(prefix = "agent-memory", name = "mode", havingValue = "distributed")
    static class MilvusStoreConfiguration {
        @Bean
        @ConditionalOnMissingBean
        LongTermMemoryStore longTermMemoryStore(VectorStore vectorStore, JsonMapper jsonMapper) {
            return new MilvusLongTermMemoryStore(vectorStore, jsonMapper);
        }
    }
}
