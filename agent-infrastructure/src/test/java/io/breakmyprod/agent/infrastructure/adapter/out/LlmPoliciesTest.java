package io.breakmyprod.agent.infrastructure.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.AgentPrompts;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.DailyTokenBudget;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.FallbackPolicy;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

class LlmPoliciesTest {

    private static final AgentReply<String> MODEL = new AgentReply<>("model", "llm", new TokenUsage(60, 40), List.of());
    private static final AgentReply<String> RULES = AgentReply.of("rules", "regras");

    private final Clock clock = mock(Clock.class);
    private final FallbackPolicy policy = new FallbackPolicy(new DailyTokenBudget(150, clock));

    @BeforeEach
    void today() {
        when(clock.instant()).thenReturn(Instant.parse("2026-12-18T23:59:00Z"));
    }

    @Test
    void usesTheModelUntilTheBudgetEndsAndAgainTheNextDay() {
        assertThat(policy.call(() -> MODEL, () -> RULES)).isSameAs(MODEL);
        assertThat(policy.call(() -> MODEL, () -> RULES)).isSameAs(MODEL);
        assertThat(policy.call(() -> MODEL, () -> RULES)).isSameAs(RULES);

        when(clock.instant()).thenReturn(Instant.parse("2026-12-19T00:00:00Z"));
        assertThat(policy.call(() -> MODEL, () -> RULES)).isSameAs(MODEL);
    }

    @Test
    void usesTheRulesWhenTheModelFails() {
        AgentReply<String> reply = policy.call(() -> {
            throw new IllegalStateException("429");
        }, () -> RULES);

        assertThat(reply).isSameAs(RULES);
    }

    @Test
    void aMissingPromptStopsTheStart() throws IOException {
        Resource prompt = mock(Resource.class);
        when(prompt.getContentAsString(any())).thenThrow(new IOException("missing"));
        ResourceLoader resources = mock(ResourceLoader.class);
        when(resources.getResource(anyString())).thenReturn(prompt);

        assertThatThrownBy(() -> AgentPrompts.load(resources)).isInstanceOf(UncheckedIOException.class);
    }
}
