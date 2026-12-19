package io.breakmyprod.agent.domain.evidence;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Everything collected about one incident. It is all the agents get to see. */
public record EvidenceDossier(List<Evidence> items) {

    public EvidenceDossier {
        items = List.copyOf(items);
    }

    /** Adds evidence. When a reference repeats, the newest content wins. */
    public EvidenceDossier with(List<Evidence> more) {
        Map<String, Evidence> byReference = Stream.concat(items.stream(), more.stream())
                .collect(Collectors.toMap(Evidence::reference, item -> item, (older, newer) -> newer,
                        LinkedHashMap::new));
        return new EvidenceDossier(List.copyOf(byReference.values()));
    }

    /** True when the diagnosis cites evidence and every citation exists here. Catches invented sources. */
    public boolean supports(Diagnosis diagnosis) {
        return !diagnosis.citations().isEmpty() && references().containsAll(diagnosis.citations());
    }

    public Set<String> references() {
        return items.stream().map(Evidence::reference).collect(Collectors.toUnmodifiableSet());
    }

    public String text() {
        return items.stream()
                .map(item -> "[%s]%n%s".formatted(item.reference(), item.content()))
                .collect(Collectors.joining(System.lineSeparator() + System.lineSeparator()));
    }
}
