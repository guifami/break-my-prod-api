package io.breakmyprod.agent.infrastructure.adapter.out.llm;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

public record AgentPrompts(String triage, String investigator, String reviewer, String fixer) {

    public static AgentPrompts load(ResourceLoader resources) {
        return new AgentPrompts(
                read(resources.getResource("classpath:prompts/triage.md")),
                read(resources.getResource("classpath:prompts/investigator.md")),
                read(resources.getResource("classpath:prompts/reviewer.md")),
                read(resources.getResource("classpath:prompts/fixer.md")));
    }

    private static String read(Resource prompt) {
        try {
            return prompt.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
