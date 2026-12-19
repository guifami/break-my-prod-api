package io.breakmyprod.agent.infrastructure.adapter.out.lab;

import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.domain.evidence.SystemHealth;
import io.breakmyprod.agent.domain.patch.SourceFile;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.util.Map;
import java.util.stream.Collectors;
import tools.jackson.databind.json.JsonMapper;

/** Reads the shop through the MCP server of the chaos lab, the same door the agents use. */
public class McpTelemetry implements Telemetry {

    private final McpSyncClient lab;
    private final JsonMapper json;

    public McpTelemetry(McpSyncClient lab, JsonMapper json) {
        this.lab = lab;
        this.json = json;
    }

    @Override
    public SystemHealth health() {
        return json.readValue(call("get_health", Map.of()), SystemHealth.class);
    }

    @Override
    public String recentLogs() {
        return call("get_recent_logs", Map.of());
    }

    @Override
    public SourceFile source(String component) {
        return json.readValue(call("read_source", Map.of("component", component)), SourceFile.class);
    }

    private String call(String tool, Map<String, Object> arguments) {
        CallToolResult result = lab.callTool(new CallToolRequest(tool, arguments));
        String text = result.content().stream()
                .filter(TextContent.class::isInstance)
                .map(TextContent.class::cast)
                .map(TextContent::text)
                .collect(Collectors.joining("\n"));
        if (Boolean.TRUE.equals(result.isError())) {
            throw new TelemetryException(tool, text);
        }
        return text;
    }
}
