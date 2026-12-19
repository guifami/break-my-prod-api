package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.evidence.Evidence;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import java.util.List;

/**
 * Answer of an agent plus what it took to produce it.
 *
 * @param engine what answered: a model name, or the deterministic rules
 * @param gathered evidence the agent fetched by itself through tools
 */
public record AgentReply<T>(T value, String engine, TokenUsage usage, List<Evidence> gathered) {

    public AgentReply {
        gathered = List.copyOf(gathered);
    }

    public static <T> AgentReply<T> of(T value, String engine) {
        return new AgentReply<>(value, engine, TokenUsage.NONE, List.of());
    }
}
