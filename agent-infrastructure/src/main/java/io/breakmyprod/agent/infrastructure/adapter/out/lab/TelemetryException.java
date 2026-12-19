package io.breakmyprod.agent.infrastructure.adapter.out.lab;

public class TelemetryException extends RuntimeException {

    public TelemetryException(String tool, String reason) {
        super("MCP tool %s failed: %s".formatted(tool, reason));
    }
}
