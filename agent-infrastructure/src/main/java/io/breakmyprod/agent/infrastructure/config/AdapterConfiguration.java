package io.breakmyprod.agent.infrastructure.config;

import io.breakmyprod.agent.application.incident.PullRequestsDisabledException;
import io.breakmyprod.agent.application.port.in.InvestigateIncidentUseCase;
import io.breakmyprod.agent.application.port.out.ChaosControl;
import io.breakmyprod.agent.application.port.out.InvestigationDispatcher;
import io.breakmyprod.agent.application.port.out.PullRequestGateway;
import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.infrastructure.adapter.in.rest.OwnerGate;
import io.breakmyprod.agent.infrastructure.adapter.out.github.GitHubPullRequestGateway;
import io.breakmyprod.agent.infrastructure.adapter.out.knowledge.HostedEmbeddingModel;
import io.breakmyprod.agent.infrastructure.adapter.out.lab.HttpChaosControl;
import io.breakmyprod.agent.infrastructure.adapter.out.lab.McpTelemetry;
import io.breakmyprod.agent.infrastructure.adapter.out.messaging.AsyncInvestigationDispatcher;
import io.modelcontextprotocol.client.McpSyncClient;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.json.JsonMapper;

/** Adapters that need configuration values. The others are discovered by component scan. */
@Configuration(proxyBeanMethods = false)
class AdapterConfiguration {

    @Bean
    ChaosControl chaosControl(RestClient.Builder builder, AgentProperties properties) {
        return new HttpChaosControl(builder, properties.lab().url(), properties.lab().token());
    }

    /** The lab is the only MCP server configured, so it is the first client. */
    @Bean
    Telemetry telemetry(List<McpSyncClient> mcpClients, JsonMapper json) {
        return new McpTelemetry(mcpClients.get(0), json);
    }

    @Bean
    PullRequestGateway pullRequestGateway(RestClient.Builder builder, AgentProperties properties) {
        AgentProperties.GitHub github = properties.github();
        if (github.token().isBlank()) {
            return draft -> {
                throw new PullRequestsDisabledException();
            };
        }
        return new GitHubPullRequestGateway(builder, github.apiUrl(), github.repository(), github.token(),
                github.baseBranch());
    }

    @Bean
    OwnerGate ownerGate(AgentProperties properties) {
        return new OwnerGate(properties.ownerToken());
    }

    /** One thread is enough: the lab runs one incident at a time. */
    @Bean(destroyMethod = "shutdownNow")
    ExecutorService investigationExecutor() {
        return Executors.newSingleThreadExecutor(task -> new Thread(task, "investigation"));
    }

    @Bean
    InvestigationDispatcher investigationDispatcher(ExecutorService investigationExecutor,
                                                    InvestigateIncidentUseCase investigation) {
        return new AsyncInvestigationDispatcher(investigationExecutor, investigation);
    }

    @Bean
    @ConditionalOnProperty(name = "spring.ai.model.embedding", havingValue = "hosted")
    EmbeddingModel hostedEmbeddingModel(RestClient.Builder builder, AgentProperties properties) {
        AgentProperties.Embedding embedding = properties.embedding();
        return new HostedEmbeddingModel(builder, embedding.baseUrl(), embedding.apiKey(), embedding.model());
    }

    @Bean
    @ConditionalOnProperty(name = "spring.ai.vectorstore.type", havingValue = "simple")
    VectorStore inMemoryVectorStore(EmbeddingModel embeddings) {
        return SimpleVectorStore.builder(embeddings).build();
    }

    @Bean
    WebMvcConfigurer cors(AgentProperties properties) {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/api/**")
                        .allowedOrigins(properties.allowedOrigins().toArray(String[]::new))
                        .allowedMethods("GET", "POST");
            }
        };
    }
}
