package io.breakmyprod.agent.infrastructure.adapter.in.mcp;

import io.breakmyprod.agent.application.port.in.QueryIncidentsUseCase;
import io.breakmyprod.agent.application.port.in.SearchKnowledgeUseCase;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.infrastructure.adapter.view.IncidentView;
import io.breakmyprod.agent.infrastructure.adapter.view.KnowledgeView;
import io.breakmyprod.agent.infrastructure.adapter.view.ScoreboardView;
import io.breakmyprod.agent.infrastructure.adapter.view.TimelineEventView;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** Public, read-only MCP server: anyone can plug this project into their own AI client. */
@Component
public class IncidentMcpTools {

    private static final int LATEST = 10;
    private static final int KNOWLEDGE_RESULTS = 3;

    private final QueryIncidentsUseCase incidents;
    private final SearchKnowledgeUseCase knowledge;

    public record Incidents(List<IncidentView> incidents) {
    }

    public record IncidentReport(IncidentView incident, List<TimelineEventView> timeline) {
    }

    public record KnowledgeResults(List<KnowledgeView> results) {
    }

    public IncidentMcpTools(QueryIncidentsUseCase incidents, SearchKnowledgeUseCase knowledge) {
        this.incidents = incidents;
        this.knowledge = knowledge;
    }

    @McpTool(name = "list_incidents", description = "Latest incidents, newest first, with diagnosis and outcome",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public Incidents latest() {
        return new Incidents(incidents.latest(LATEST).stream().map(IncidentView::of).toList());
    }

    @McpTool(name = "get_incident", description = "One incident with every step the agents took",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public IncidentReport incident(@McpToolParam(description = "Incident id (UUID)") String id) {
        IncidentId incident = new IncidentId(UUID.fromString(id));
        return new IncidentReport(IncidentView.of(incidents.byId(incident)),
                incidents.timeline(incident, 0).stream().map(TimelineEventView::of).toList());
    }

    @McpTool(name = "search_knowledge", description = "Searches runbooks and postmortems (in Portuguese)",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public KnowledgeResults search(@McpToolParam(description = "What to look for") String query) {
        return new KnowledgeResults(knowledge.search(query, KNOWLEDGE_RESULTS).stream()
                .map(KnowledgeView::of).toList());
    }

    @McpTool(name = "get_scoreboard", description = "How often the agents find the real root cause",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public ScoreboardView scoreboard() {
        return ScoreboardView.of(incidents.scoreboard());
    }
}
