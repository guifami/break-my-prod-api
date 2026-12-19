package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.Scoreboard;
import java.util.List;
import java.util.Optional;

public interface IncidentRepository {

    void add(Incident incident);

    /** Compare-and-set: writes only if the stored status is still {@code expected}. */
    boolean replace(IncidentStatus expected, Incident next);

    Optional<Incident> findById(IncidentId id);

    List<Incident> findActive();

    /** Newest first. */
    List<Incident> findLatest(int limit);

    /** Newest first. */
    List<Incident> findResolved(int limit);

    Scoreboard scoreboard();
}
