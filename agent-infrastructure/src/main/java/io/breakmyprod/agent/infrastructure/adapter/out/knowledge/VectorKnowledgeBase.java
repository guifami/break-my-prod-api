package io.breakmyprod.agent.infrastructure.adapter.out.knowledge;

import io.breakmyprod.agent.application.port.out.KnowledgeIndex;
import io.breakmyprod.agent.application.port.out.KnowledgeSearcher;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import io.breakmyprod.agent.domain.knowledge.KnowledgeKind;
import java.util.List;
import java.util.Map;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

/** Semantic search. Works with any Spring AI vector store: in memory locally, pgvector in production. */
@Component
public class VectorKnowledgeBase implements KnowledgeSearcher, KnowledgeIndex {

    private static final String KIND = "kind";
    private static final String TITLE = "title";

    private final VectorStore store;

    public VectorKnowledgeBase(VectorStore store) {
        this.store = store;
    }

    @Override
    public void index(List<KnowledgeDocument> documents) {
        store.add(documents.stream()
                .map(document -> new Document(document.id(), document.content(),
                        Map.of(KIND, document.kind().name(), TITLE, document.title())))
                .toList());
    }

    @Override
    public List<KnowledgeDocument> search(String query, int limit) {
        return store.similaritySearch(SearchRequest.builder().query(query).topK(limit).build()).stream()
                .map(match -> new KnowledgeDocument(match.getId(),
                        KnowledgeKind.valueOf(match.getMetadata().get(KIND).toString()),
                        match.getMetadata().get(TITLE).toString(), match.getText()))
                .toList();
    }
}
