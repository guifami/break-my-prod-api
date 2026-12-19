package io.breakmyprod.agent.infrastructure.adapter.out.llm;

import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.domain.evidence.Evidence;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import java.util.List;
import java.util.function.Function;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.tool.ToolCallback;

/**
 * One conversation turn with a model. Messages are sent as they are, never as templates, because evidence
 * is untrusted text and may contain braces.
 */
public class AgentChat {

    private final ChatClient client;

    public AgentChat(ChatClient client) {
        this.client = client;
    }

    public <A, T> AgentReply<T> ask(String instructions, String input, Class<A> answerType, Function<A, T> mapper) {
        return ask(instructions, input, answerType, mapper, new ToolRecorder(List.of(), 0));
    }

    public <A, T> AgentReply<T> ask(String instructions, String input, Class<A> answerType, Function<A, T> mapper,
                                    ToolRecorder tools) {
        ResponseEntity<ChatResponse, A> answer = request(instructions, input, tools.callbacks())
                .call()
                .responseEntity(answerType);
        return reply(mapper.apply(answer.entity()), answer.response(), tools.evidence());
    }

    public <T> AgentReply<T> askText(String instructions, String input, Function<String, T> mapper) {
        ChatResponse response = request(instructions, input, List.of()).call().chatResponse();
        return reply(mapper.apply(response.getResult().getOutput().getText()), response, List.of());
    }

    private ChatClient.ChatClientRequestSpec request(String instructions, String input, List<ToolCallback> tools) {
        return client.prompt()
                .messages(new SystemMessage(instructions), new UserMessage(input))
                .toolCallbacks(tools);
    }

    private static <T> AgentReply<T> reply(T value, ChatResponse response, List<Evidence> gathered) {
        Usage usage = response.getMetadata().getUsage();
        return new AgentReply<>(value, response.getMetadata().getModel(),
                new TokenUsage(usage.getPromptTokens(), usage.getCompletionTokens()), gathered);
    }
}
