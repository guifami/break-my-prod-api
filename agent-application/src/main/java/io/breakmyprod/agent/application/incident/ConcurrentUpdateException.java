package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.domain.incident.IncidentId;

public class ConcurrentUpdateException extends RuntimeException {

    public ConcurrentUpdateException(IncidentId id) {
        super("Incident %s was changed by someone else".formatted(id));
    }
}
