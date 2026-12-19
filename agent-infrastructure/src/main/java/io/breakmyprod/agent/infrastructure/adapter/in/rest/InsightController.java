package io.breakmyprod.agent.infrastructure.adapter.in.rest;

import io.breakmyprod.agent.application.port.in.QueryIncidentsUseCase;
import io.breakmyprod.agent.application.port.in.SearchKnowledgeUseCase;
import io.breakmyprod.agent.infrastructure.adapter.view.KnowledgeView;
import io.breakmyprod.agent.infrastructure.adapter.view.ScoreboardView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class InsightController {

    private static final int KNOWLEDGE_RESULTS = 5;

    private final QueryIncidentsUseCase incidents;
    private final SearchKnowledgeUseCase knowledge;

    public InsightController(QueryIncidentsUseCase incidents, SearchKnowledgeUseCase knowledge) {
        this.incidents = incidents;
        this.knowledge = knowledge;
    }

    @GetMapping("/scoreboard")
    public ScoreboardView scoreboard() {
        return ScoreboardView.of(incidents.scoreboard());
    }

    @GetMapping("/knowledge")
    public List<KnowledgeView> search(@RequestParam @NotBlank @Size(max = 300) String query) {
        return knowledge.search(query, KNOWLEDGE_RESULTS).stream().map(KnowledgeView::of).toList();
    }
}
