package io.breakmyprod.agent.application.knowledge;

import io.breakmyprod.agent.application.port.in.LoadKnowledgeUseCase;
import io.breakmyprod.agent.application.port.in.SearchKnowledgeUseCase;
import io.breakmyprod.agent.application.port.out.IncidentRepository;
import io.breakmyprod.agent.application.port.out.KnowledgeIndex;
import io.breakmyprod.agent.application.port.out.RunbookSource;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import io.breakmyprod.agent.domain.knowledge.KnowledgeHit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The memory of the agents: runbooks written by people plus postmortems of incidents they really solved. */
public class KnowledgeService implements SearchKnowledgeUseCase, LoadKnowledgeUseCase {

    private static final int POSTMORTEMS_TO_REPLAY = 50;

    private final HybridRetriever retriever;
    private final List<KnowledgeIndex> indexes;
    private final RunbookSource runbooks;
    private final IncidentRepository incidents;

    public KnowledgeService(HybridRetriever retriever, List<KnowledgeIndex> indexes, RunbookSource runbooks,
                            IncidentRepository incidents) {
        this.retriever = retriever;
        this.indexes = List.copyOf(indexes);
        this.runbooks = runbooks;
        this.incidents = incidents;
    }

    @Override
    public List<KnowledgeHit> search(String query, int limit) {
        return retriever.retrieve(query, limit);
    }

    @Override
    public int load() {
        Stream<KnowledgeDocument> postmortems = incidents.findResolved(POSTMORTEMS_TO_REPLAY).stream()
                .map(KnowledgeDocument::postmortemOf)
                .flatMap(Optional::stream);
        Map<String, KnowledgeDocument> newestById = Stream.concat(runbooks.load().stream(), postmortems)
                .collect(Collectors.toMap(KnowledgeDocument::id, document -> document, (newest, older) -> newest));
        index(List.copyOf(newestById.values()));
        return newestById.size();
    }

    public void learnFrom(Incident incident) {
        KnowledgeDocument.postmortemOf(incident).map(List::of).ifPresent(this::index);
    }

    private void index(List<KnowledgeDocument> documents) {
        indexes.forEach(index -> index.index(documents));
    }
}
