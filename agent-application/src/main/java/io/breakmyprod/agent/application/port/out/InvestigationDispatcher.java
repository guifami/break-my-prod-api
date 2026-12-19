package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.incident.IncidentId;

public interface InvestigationDispatcher {

    void dispatch(IncidentId id);
}
