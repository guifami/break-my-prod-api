package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.domain.incident.IncidentId;

/** Someone else's incident is still running. Carries its id so the visitor can watch it. */
public class LabBusyException extends RuntimeException {

    private final transient IncidentId activeIncident;

    public LabBusyException(IncidentId activeIncident) {
        super("Incident %s is still running".formatted(activeIncident));
        this.activeIncident = activeIncident;
    }

    public IncidentId activeIncident() {
        return activeIncident;
    }
}
