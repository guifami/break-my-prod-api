package io.breakmyprod.agent.infrastructure.config;

import io.breakmyprod.agent.application.investigation.EvidenceSanitizer;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.AgentChat;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.AgentPrompts;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.DailyTokenBudget;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.FallbackPolicy;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.LlmAgents;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.ToolRecorder;
import io.breakmyprod.agent.infrastructure.adapter.out.rules.RuleBasedAgents;
import java.time.Clock;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;

/** Chooses who investigates: {@code agent.engine=rules} needs no key, {@code agent.engine=llm} uses a model. */
@Configuration(proxyBeanMethods = false)
class AgentTeamConfiguration {

    private static final String ENGINE = "agent.engine";

    @Bean
    RuleBasedAgents ruleBasedAgents() {
        return new RuleBasedAgents();
    }

    @Bean
    @ConditionalOnProperty(name = ENGINE, havingValue = "rules")
    AgentTeam rulesTeam(RuleBasedAgents rules) {
        return new AgentTeam(rules::triage, rules::investigate, rules::review, rules::write);
    }

    @Bean
    @ConditionalOnProperty(name = ENGINE, havingValue = "llm")
    LlmAgents llmAgents(OpenAiChatModel reasoningModel, ToolCallbackProvider labTools, ResourceLoader resources,
                        EvidenceSanitizer sanitizer, AgentProperties properties) {
        return new LlmAgents(
                new AgentChat(ChatClient.create(triageModel(properties.triage()))),
                new AgentChat(ChatClient.create(reasoningModel)),
                AgentPrompts.load(resources),
                () -> new ToolRecorder(List.of(labTools.getToolCallbacks()), properties.llm().maxToolCalls(),
                        sanitizer::sanitize));
    }

    @Bean
    @ConditionalOnProperty(name = ENGINE, havingValue = "llm")
    AgentTeam llmTeam(LlmAgents llm, RuleBasedAgents rules, AgentProperties properties, Clock clock) {
        FallbackPolicy policy = new FallbackPolicy(new DailyTokenBudget(properties.llm().dailyTokens(), clock));
        return new AgentTeam(
                dossier -> policy.call(() -> llm.triage(dossier), () -> rules.triage(dossier)),
                brief -> policy.call(() -> llm.investigate(brief), () -> rules.investigate(brief)),
                (diagnosis, dossier) -> policy.call(() -> llm.review(diagnosis, dossier),
                        () -> rules.review(diagnosis, dossier)),
                (diagnosis, source) -> policy.call(() -> llm.write(diagnosis, source),
                        () -> rules.write(diagnosis, source)));
    }

    private static OpenAiChatModel triageModel(AgentProperties.Triage triage) {
        return OpenAiChatModel.builder()
                .options(OpenAiChatOptions.builder()
                        .baseUrl(triage.baseUrl())
                        .apiKey(triage.apiKey())
                        .model(triage.model())
                        .temperature(0.0)
                        .maxTokens(triage.maxTokens())
                        .build())
                .build();
    }
}
