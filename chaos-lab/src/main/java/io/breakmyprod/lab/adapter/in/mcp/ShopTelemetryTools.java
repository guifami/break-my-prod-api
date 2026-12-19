package io.breakmyprod.lab.adapter.in.mcp;

import io.breakmyprod.lab.application.port.in.ObserveShopUseCase;
import io.breakmyprod.lab.domain.ShopSource;
import io.breakmyprod.lab.domain.SystemHealth;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** Read-only MCP tools. There is no tool that changes the shop, on purpose. */
@Component
public class ShopTelemetryTools {

    private final ObserveShopUseCase shop;

    public ShopTelemetryTools(ObserveShopUseCase shop) {
        this.shop = shop;
    }

    @McpTool(name = "get_health", description = "Current metrics of the online shop and whether it is healthy",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public SystemHealth health() {
        return shop.health();
    }

    @McpTool(name = "get_recent_logs", description = "Last log lines written by the online shop",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public String recentLogs() {
        return String.join("\n", shop.recentLogs());
    }

    @McpTool(name = "get_thread_dump",
            description = "Stack traces of the threads running shop code, with the locks they wait for",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public String threadDump() {
        return shop.threadDump();
    }

    @McpTool(name = "read_source", description = "Java source code of one component of the shop",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public ShopSource source(
            @McpToolParam(description = "One of: CartCache, StockTransfer, OrderStore, PaymentDispatcher")
            String component) {
        return shop.source(component);
    }
}
