package io.breakmyprod.agent.application.knowledge;

import io.breakmyprod.agent.application.port.out.KnowledgeSearcher;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import io.breakmyprod.agent.domain.knowledge.KnowledgeHit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Merges several searches with Reciprocal Rank Fusion, then reranks by how much of each title the query
 * covers. RRF uses positions only, so cosine and BM25 scores never need a common scale.
 */
public class HybridRetriever {

    private static final int RRF_K = 60;
    private static final int CANDIDATES = 8;
    private static final double TITLE_WEIGHT = 0.3;

    private final List<KnowledgeSearcher> searchers;

    public HybridRetriever(List<KnowledgeSearcher> searchers) {
        this.searchers = List.copyOf(searchers);
    }

    public List<KnowledgeHit> retrieve(String query, int limit) {
        Map<String, KnowledgeDocument> documents = new LinkedHashMap<>();
        Map<String, Double> fused = new HashMap<>();
        for (KnowledgeSearcher searcher : searchers) {
            List<KnowledgeDocument> ranking = searcher.search(query, CANDIDATES);
            for (int position = 0; position < ranking.size(); position++) {
                KnowledgeDocument document = ranking.get(position);
                documents.put(document.id(), document);
                fused.merge(document.id(), 1.0 / (RRF_K + position + 1), Double::sum);
            }
        }
        double best = (double) searchers.size() / (RRF_K + 1);
        Set<String> queryTerms = new HashSet<>(TextTerms.of(query));
        return documents.values().stream()
                .map(document -> new KnowledgeHit(document,
                        (1 - TITLE_WEIGHT) * fused.get(document.id()) / best
                                + TITLE_WEIGHT * titleCoverage(document, queryTerms)))
                .sorted(Comparator.comparingDouble(KnowledgeHit::score).reversed())
                .limit(limit)
                .toList();
    }

    private static double titleCoverage(KnowledgeDocument document, Set<String> queryTerms) {
        return TextTerms.of(document.title()).stream()
                .mapToInt(term -> queryTerms.contains(term) ? 1 : 0)
                .average()
                .orElse(0);
    }
}
