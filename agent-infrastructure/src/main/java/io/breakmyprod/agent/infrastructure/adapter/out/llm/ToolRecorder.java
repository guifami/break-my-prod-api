package io.breakmyprod.agent.infrastructure.adapter.out.llm;

import io.breakmyprod.agent.domain.evidence.Evidence;
import io.breakmyprod.agent.domain.evidence.EvidenceSource;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.UnaryOperator;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

/**
 * Lends tools to one agent call, up to a limit, and keeps every result as evidence. The agent can then cite
 * what it saw, and an invented citation is caught.
 */
public class ToolRecorder {

    private final List<ToolCallback> callbacks;
    private final int maxCalls;
    private final UnaryOperator<String> sanitizer;
    private final List<Evidence> evidence = new CopyOnWriteArrayList<>();

    public ToolRecorder(List<ToolCallback> tools, int maxCalls) {
        this(tools, maxCalls, UnaryOperator.identity());
    }

    public ToolRecorder(List<ToolCallback> tools, int maxCalls, UnaryOperator<String> sanitizer) {
        this.callbacks = tools.stream().<ToolCallback>map(RecordedTool::new).toList();
        this.maxCalls = maxCalls;
        this.sanitizer = sanitizer;
    }

    List<ToolCallback> callbacks() {
        return callbacks;
    }

    List<Evidence> evidence() {
        return List.copyOf(evidence);
    }

    private final class RecordedTool implements ToolCallback {

        private final ToolCallback tool;

        private RecordedTool(ToolCallback tool) {
            this.tool = tool;
        }

        @Override
        public ToolDefinition getToolDefinition() {
            return tool.getToolDefinition();
        }

        @Override
        public String call(String input) {
            if (evidence.size() >= maxCalls) {
                return "Tool limit reached. Answer with the evidence you already have.";
            }
            String reference = "tool:" + tool.getToolDefinition().name();
            String result = sanitizer.apply(tool.call(input));
            evidence.add(new Evidence(reference, EvidenceSource.TOOL, result));
            return "Cite this as %s%n%s".formatted(reference, result);
        }
    }
}
