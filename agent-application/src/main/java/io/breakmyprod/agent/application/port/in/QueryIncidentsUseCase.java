package io.breakmyprod.agent.application.port.in;

import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.Scoreboard;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import java.util.List;
import java.util.Optional;

public interface QueryIncidentsUseCase {

    Incident byId(IncidentId id);

    Optional<Incident> active();

    List<Incident> latest(int limit);

    List<TimelineEvent> timeline(IncidentId id, long afterSequence);

    Scoreboard scoreboard();
}
