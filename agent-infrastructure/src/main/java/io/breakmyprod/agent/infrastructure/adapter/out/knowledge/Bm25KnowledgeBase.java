package io.breakmyprod.agent.infrastructure.adapter.out.knowledge;

import io.breakmyprod.agent.application.knowledge.TextTerms;
import io.breakmyprod.agent.application.port.out.KnowledgeIndex;
import io.breakmyprod.agent.application.port.out.KnowledgeSearcher;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Keyword search with BM25. Finds exact names such as classes and exceptions, where embeddings are weak. */
@Component
public class Bm25KnowledgeBase implements KnowledgeSearcher, KnowledgeIndex {

    private static final double K1 = 1.2;
    private static final double B = 0.75;

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    private record Entry(KnowledgeDocument document, Map<String, Long> frequencies, long length) {
    }

    private record Match(KnowledgeDocument document, double score) {
    }

    @Override
    public void index(List<KnowledgeDocument> documents) {
        documents.forEach(document -> entries.put(document.id(), entryOf(document)));
    }

    @Override
    public List<KnowledgeDocument> search(String query, int limit) {
        Collection<Entry> corpus = List.copyOf(entries.values());
        Set<String> terms = new HashSet<>(TextTerms.of(query));
        double averageLength = corpus.stream().mapToLong(Entry::length).average().orElse(1);
        return corpus.stream()
                .map(entry -> new Match(entry.document(), score(entry, terms, corpus, averageLength)))
                .filter(match -> match.score() > 0)
                .sorted(Comparator.comparingDouble(Match::score).reversed())
                .limit(limit)
                .map(Match::document)
                .toList();
    }

    private static double score(Entry entry, Set<String> terms, Collection<Entry> corpus, double averageLength) {
        double lengthPenalty = K1 * (1 - B + B * entry.length() / averageLength);
        return terms.stream()
                .filter(entry.frequencies()::containsKey)
                .mapToDouble(term -> {
                    double frequency = entry.frequencies().get(term);
                    return rarity(term, corpus) * frequency * (K1 + 1) / (frequency + lengthPenalty);
                })
                .sum();
    }

    private static double rarity(String term, Collection<Entry> corpus) {
        long containing = corpus.stream().filter(entry -> entry.frequencies().containsKey(term)).count();
        return Math.log(1 + (corpus.size() - containing + 0.5) / (containing + 0.5));
    }

    private static Entry entryOf(KnowledgeDocument document) {
        List<String> terms = TextTerms.of(document.title() + " " + document.content());
        return new Entry(document,
                terms.stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting())),
                terms.size());
    }
}
