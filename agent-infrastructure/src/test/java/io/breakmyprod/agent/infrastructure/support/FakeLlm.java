package io.breakmyprod.agent.infrastructure.support;

import io.breakmyprod.agent.infrastructure.support.StubHttpServer.Request;
import io.breakmyprod.agent.infrastructure.support.StubHttpServer.Response;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/** An OpenAI-compatible API with scripted answers. Checks the real wire format without a key. */
public class FakeLlm implements AutoCloseable {

    public static final String PATCHED =
            "package io.breakmyprod.lab.shop;\n\npublic class StockTransfer {\n    // ordered locks\n}\n";

    private final JsonMapper json = JsonMapper.builder().build();
    private final BagOfWordsEmbedding embeddings = new BagOfWordsEmbedding();
    private final StubHttpServer server = new StubHttpServer(this::respond);
    private volatile String triageAnswer = "The label is DEADLOCK.";
    private volatile int toolRounds = 1;
    private volatile boolean down;

    public String url() {
        return server.url() + "/v1";
    }

    public List<Request> requests() {
        return server.requests();
    }

    public void answerTriageWith(String answer) {
        triageAnswer = answer;
    }

    public void askForTools(int rounds) {
        toolRounds = rounds;
    }

    public void goDown(boolean unavailable) {
        down = unavailable;
    }

    private Response respond(Request request) {
        if (down) {
            return new Response(400, "{\"error\":{\"message\":\"model is gone\"}}");
        }
        if (request.path().endsWith("/embeddings")) {
            return embeddings(request);
        }
        String body = request.body();
        if (body.contains("exactly one label")) {
            return message(triageAnswer);
        }
        if (body.contains("tentar refutá-los")) {
            return message(json.writeValueAsString(Map.of("approved", true, "critique", "Os sintomas combinam.")));
        }
        if (body.contains("Você corrige defeitos")) {
            return message(json.writeValueAsString(
                    Map.of("javaSource", PATCHED, "explanation", "Locks na mesma ordem.")));
        }
        long toolResults = body.split("\"role\":\"tool\"", -1).length - 1L;
        return toolResults < toolRounds ? toolCall((int) toolResults) : message(json.writeValueAsString(Map.of(
                "rootCause", "DEADLOCK", "component", "StockTransfer", "summary", "Locks em ordens opostas.",
                "confidence", 0.93, "citations", List.of("[logs]", "tool:get_thread_dump"))));
    }

    /** Leaves {@code usage} out, as some APIs do. */
    private Response embeddings(Request request) {
        String text = json.readTree(request.body()).get("input").get(0).asString();
        return Response.json(json.writeValueAsString(
                Map.of("data", List.of(Map.of("index", 0, "embedding", embeddings.embed(text))))));
    }

    private Response message(String content) {
        return completion("stop", Map.of("role", "assistant", "content", content));
    }

    private Response toolCall(int round) {
        return completion("tool_calls", Map.of("role", "assistant", "content", "", "tool_calls", List.of(Map.of(
                "id", "call-" + round, "type", "function",
                "function", Map.of("name", "get_thread_dump", "arguments", "{}")))));
    }

    private Response completion(String finishReason, Map<String, Object> message) {
        return Response.json(json.writeValueAsString(Map.of(
                "id", "chat-1", "object", "chat.completion", "created", 1, "model", "fake-model",
                "choices", List.of(Map.of("index", 0, "finish_reason", finishReason, "message", message)),
                "usage", Map.of("prompt_tokens", 100, "completion_tokens", 10, "total_tokens", 110))));
    }

    @Override
    public void close() {
        server.close();
    }
}
