package io.breakmyprod.agent.infrastructure.support;

import io.breakmyprod.agent.infrastructure.support.StubHttpServer.Request;
import io.breakmyprod.agent.infrastructure.support.StubHttpServer.Response;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Speaks the two protocols of the chaos lab: MCP for reading and the internal API for breaking. */
public class FakeLab implements AutoCloseable {

    public static final String SOURCE = "package io.breakmyprod.lab.shop;\n\npublic class StockTransfer {\n}\n";

    private final JsonMapper json = JsonMapper.builder().build();
    private final StubHttpServer server = new StubHttpServer(this::respond);
    private volatile boolean broken;

    public String url() {
        return server.url();
    }

    public List<String> controlCalls() {
        return server.requests().stream().map(Request::path).filter(path -> path.startsWith("/internal")).toList();
    }

    public List<Request> requests() {
        return server.requests();
    }

    private Response respond(Request request) {
        if (request.path().startsWith("/internal")) {
            broken = request.path().startsWith("/internal/faults");
            return new Response(204, "");
        }
        if (!"POST".equals(request.method())) {
            return new Response(405, "");
        }
        JsonNode message = json.readTree(request.body());
        return message.has("id") ? answer(message) : new Response(202, "");
    }

    private Response answer(JsonNode message) {
        Object result = switch (message.get("method").asString()) {
            case "initialize" -> Map.of(
                    "protocolVersion", message.get("params").get("protocolVersion").asString(),
                    "capabilities", Map.of("tools", Map.of()),
                    "serverInfo", Map.of("name", "fake-lab", "version", "1"));
            case "tools/list" -> Map.of("tools", List.of(
                    tool("get_thread_dump"), tool("read_source")));
            case "tools/call" -> call(message.get("params"));
            default -> Map.of();
        };
        return Response.json(json.writeValueAsString(
                Map.of("jsonrpc", "2.0", "id", message.get("id"), "result", result)));
    }

    private static Map<String, Object> tool(String name) {
        return Map.of("name", name, "description", name, "inputSchema", Map.of("type", "object", "properties", Map.of()));
    }

    private Map<String, Object> call(JsonNode params) {
        String text = switch (params.get("name").asString()) {
            case "get_health" -> json.writeValueAsString(Map.of("healthy", !broken,
                    "metrics", Map.of("jvm.threads.deadlocked", broken ? 2.0 : 0.0)));
            case "get_recent_logs" -> "INFO [stock-worker-1] StockTransfer - now waiting for warehouse-south";
            case "get_thread_dump" -> "\"stock-worker-1\" WAITING held by stock-worker-2 token=abc";
            default -> source(params.get("arguments").path("component").asString(""));
        };
        return Map.of("content", List.of(Map.of("type", "text", "text", text)), "isError", text.startsWith("Unknown"));
    }

    private String source(String component) {
        return "StockTransfer".equals(component)
                ? json.writeValueAsString(Map.of("component", component, "path", "lab/StockTransfer.java",
                        "content", SOURCE))
                : "Unknown component '" + component + "'";
    }

    @Override
    public void close() {
        server.close();
    }
}
