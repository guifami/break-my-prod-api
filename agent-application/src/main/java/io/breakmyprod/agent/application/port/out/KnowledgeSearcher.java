package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import java.util.List;

/** One way of searching the knowledge base. Results come best first. */
public interface KnowledgeSearcher {

    List<KnowledgeDocument> search(String query, int limit);
}
