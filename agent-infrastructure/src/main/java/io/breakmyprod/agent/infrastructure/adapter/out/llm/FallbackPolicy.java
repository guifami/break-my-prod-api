package io.breakmyprod.agent.infrastructure.adapter.out.llm;

import io.breakmyprod.agent.application.port.out.AgentReply;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Uses the language model while there is budget and it answers. Otherwise uses the rules. */
public class FallbackPolicy {

    private static final Logger LOG = LoggerFactory.getLogger(FallbackPolicy.class);

    private final DailyTokenBudget budget;

    public FallbackPolicy(DailyTokenBudget budget) {
        this.budget = budget;
    }

    public <T> AgentReply<T> call(Supplier<AgentReply<T>> model, Supplier<AgentReply<T>> rules) {
        if (!budget.available()) {
            LOG.info("Daily token budget is over, using rules");
            return rules.get();
        }
        try {
            AgentReply<T> reply = model.get();
            budget.spend(reply.usage().total());
            return reply;
        } catch (RuntimeException failure) {
            LOG.warn("Language model failed, using rules", failure);
            return rules.get();
        }
    }
}
