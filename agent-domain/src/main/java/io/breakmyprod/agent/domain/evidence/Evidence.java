package io.breakmyprod.agent.domain.evidence;

import java.util.Objects;

/** A fact the agents may cite, identified by a short reference such as {@code logs} or {@code runbook:deadlock}. */
public record Evidence(String reference, EvidenceSource source, String content) {

    public Evidence {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(content, "content");
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("Evidence needs a reference");
        }
    }
}
