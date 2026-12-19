package io.breakmyprod.agent.infrastructure.adapter.out.knowledge;

import io.breakmyprod.agent.application.port.out.KnowledgeIndex;
import io.breakmyprod.agent.application.port.out.KnowledgeSearcher;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import io.breakmyprod.agent.domain.knowledge.KnowledgeKind;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

/**
 * Semantic search. Works with any Spring AI vector store: in memory locally, pgvector in production.
 * When embeddings fail it finds nothing, the keyword search answers alone, and the next search tries again.
 */
@Component
public class VectorKnowledgeBase implements KnowledgeSearcher, KnowledgeIndex {

    private static final Logger LOG = LoggerFactory.getLogger(VectorKnowledgeBase.class);
    private static final String KIND = "kind";
    private static final String TITLE = "title";

    private final VectorStore store;
    private final Map<String, KnowledgeDocument> pending = new LinkedHashMap<>();

    public VectorKnowledgeBase(VectorStore store) {
        this.store = store;
    }

    @Override
    public synchronized void index(List<KnowledgeDocument> documents) {
        documents.forEach(document -> pending.put(document.id(), document));
        try {
            storePending();
        } catch (RuntimeException failure) {
            LOG.warn("{} documents wait for embeddings: {}", pending.size(), failure.toString());
        }
    }

    @Override
    public synchronized List<KnowledgeDocument> search(String query, int limit) {
        try {
            storePending();
            return store.similaritySearch(SearchRequest.builder().query(query).topK(limit).build()).stream()
                    .map(match -> new KnowledgeDocument(match.getId(),
                            KnowledgeKind.valueOf(match.getMetadata().get(KIND).toString()),
                            match.getMetadata().get(TITLE).toString(), match.getText()))
                    .toList();
        } catch (RuntimeException failure) {
            LOG.warn("Semantic search is unavailable: {}", failure.toString());
            return List.of();
        }
    }

    private void storePending() {
        if (pending.isEmpty()) {
            return;
        }
        store.add(pending.values().stream()
                .map(document -> new Document(document.id(), document.content(),
                        Map.of(KIND, document.kind().name(), TITLE, document.title())))
                .toList());
        pending.clear();
    }
}
