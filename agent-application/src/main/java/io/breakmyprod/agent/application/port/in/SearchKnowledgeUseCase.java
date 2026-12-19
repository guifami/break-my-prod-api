package io.breakmyprod.agent.application.port.in;

import io.breakmyprod.agent.domain.knowledge.KnowledgeHit;
import java.util.List;

public interface SearchKnowledgeUseCase {

    List<KnowledgeHit> search(String query, int limit);
}
