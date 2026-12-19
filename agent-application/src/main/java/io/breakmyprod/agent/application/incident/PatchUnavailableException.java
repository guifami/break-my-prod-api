package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.domain.incident.IncidentId;

public class PatchUnavailableException extends RuntimeException {

    public PatchUnavailableException(IncidentId id) {
        super("Incident %s has no patch to publish".formatted(id));
    }
}
