package io.breakmyprod.agent.infrastructure.support;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class TestEmbeddings {

    @Bean
    EmbeddingModel embeddingModel() {
        return new BagOfWordsEmbedding();
    }
}
