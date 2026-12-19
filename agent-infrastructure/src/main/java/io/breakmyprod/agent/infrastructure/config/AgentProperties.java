package io.breakmyprod.agent.infrastructure.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param ownerToken     secret of the project owner; blank disables owner actions
 * @param allowedOrigins addresses of the front end allowed by CORS
 */
@ConfigurationProperties("agent")
public record AgentProperties(String ownerToken, List<String> allowedOrigins, Lab lab, IncidentRules incident,
                              Llm llm, Triage triage, Embedding embedding, GitHub github) {

    public record Lab(String url, String token) {
    }

    /**
     * @param maxIdle             time without changes after which an active incident expires
     * @param expiryCheckInterval how often expiry is checked
     * @param maxReviewRounds     attempts to reach a diagnosis the reviewer accepts
     * @param maxEvidenceLength   characters kept from each piece of evidence
     */
    public record IncidentRules(Duration maxIdle, Duration expiryCheckInterval, int maxReviewRounds,
                                int maxEvidenceLength) {
    }

    /**
     * @param dailyTokens  budget per day; after it, rules answer
     * @param maxToolCalls MCP calls allowed per investigation round
     */
    public record Llm(long dailyTokens, int maxToolCalls) {
    }

    /** Model used for triage. Point it at the fine-tuned model to use it. */
    public record Triage(String baseUrl, String apiKey, String model, int maxTokens) {
    }

    /** Model used when embeddings come from an API instead of running inside the JVM. */
    public record Embedding(String baseUrl, String apiKey, String model) {
    }

    /** Blank token disables pull requests. */
    public record GitHub(String apiUrl, String token, String repository, String baseBranch) {
    }
}
