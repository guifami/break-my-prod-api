package io.breakmyprod.agent.domain.diagnosis;

import io.breakmyprod.agent.domain.incident.RootCause;
import java.util.List;
import java.util.Objects;

public record Diagnosis(RootCause rootCause, String component, String summary, double confidence,
                        List<String> citations) {

    public Diagnosis {
        Objects.requireNonNull(rootCause, "rootCause");
        Objects.requireNonNull(component, "component");
        Objects.requireNonNull(summary, "summary");
        citations = List.copyOf(citations);
        if (!(confidence >= 0 && confidence <= 1)) {
            throw new IllegalArgumentException("Confidence must be between 0 and 1");
        }
    }

    public static Diagnosis unknown(String summary) {
        return new Diagnosis(RootCause.UNKNOWN, "", summary, 0, List.of());
    }
}
