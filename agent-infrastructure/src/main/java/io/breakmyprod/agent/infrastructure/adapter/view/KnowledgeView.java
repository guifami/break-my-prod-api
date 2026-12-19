package io.breakmyprod.agent.infrastructure.adapter.view;

import io.breakmyprod.agent.domain.knowledge.KnowledgeHit;
import io.breakmyprod.agent.domain.knowledge.KnowledgeKind;

public record KnowledgeView(String id, KnowledgeKind kind, String title, String content, double score) {

    public static KnowledgeView of(KnowledgeHit hit) {
        return new KnowledgeView(hit.document().id(), hit.document().kind(), hit.document().title(),
                hit.document().content(), hit.score());
    }
}
