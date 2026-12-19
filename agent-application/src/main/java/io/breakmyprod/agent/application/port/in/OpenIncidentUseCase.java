package io.breakmyprod.agent.application.port.in;

import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.Scenario;

public interface OpenIncidentUseCase {

    /** Breaks the shop and starts the investigation in the background. One incident runs at a time. */
    Incident open(Scenario scenario);
}
