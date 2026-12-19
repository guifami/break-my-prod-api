package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.domain.incident.IncidentId;

public class IncidentNotFoundException extends RuntimeException {

    public IncidentNotFoundException(IncidentId id) {
        super("Incident %s was not found".formatted(id));
    }
}
