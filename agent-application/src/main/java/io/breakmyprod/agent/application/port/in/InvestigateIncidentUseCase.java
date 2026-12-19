package io.breakmyprod.agent.application.port.in;

import io.breakmyprod.agent.domain.incident.IncidentId;

public interface InvestigateIncidentUseCase {

    void investigate(IncidentId id);
}
