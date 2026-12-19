package io.breakmyprod.agent.application.port.in;

import io.breakmyprod.agent.domain.incident.Incident;
import java.util.List;

public interface ExpireStaleIncidentsUseCase {

    /** Frees the lab when a visitor leaves or an investigation dies. */
    List<Incident> expireStale();
}
