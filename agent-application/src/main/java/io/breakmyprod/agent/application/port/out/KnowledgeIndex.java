package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import java.util.List;

public interface KnowledgeIndex {

    /** Adds or replaces documents by id. */
    void index(List<KnowledgeDocument> documents);
}
