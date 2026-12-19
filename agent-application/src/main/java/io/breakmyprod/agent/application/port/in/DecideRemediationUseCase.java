package io.breakmyprod.agent.application.port.in;

import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;

/** The human in the loop. Nothing touches the running system before an approval. */
public interface DecideRemediationUseCase {

    Incident approve(IncidentId id);

    Incident reject(IncidentId id);
}
