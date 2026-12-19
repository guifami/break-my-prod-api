package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.application.port.in.ExpireStaleIncidentsUseCase;
import io.breakmyprod.agent.application.port.out.ChaosControl;
import io.breakmyprod.agent.application.port.out.IncidentRepository;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

public class ExpireStaleIncidentsService implements ExpireStaleIncidentsUseCase {

    private final IncidentRepository incidents;
    private final IncidentLifecycle lifecycle;
    private final IncidentJournal journal;
    private final ChaosControl chaos;
    private final Duration maxIdle;
    private final Clock clock;

    public ExpireStaleIncidentsService(IncidentRepository incidents, IncidentLifecycle lifecycle,
                                       IncidentJournal journal, ChaosControl chaos, Duration maxIdle, Clock clock) {
        this.incidents = incidents;
        this.lifecycle = lifecycle;
        this.journal = journal;
        this.chaos = chaos;
        this.maxIdle = maxIdle;
        this.clock = clock;
    }

    @Override
    public List<Incident> expireStale() {
        Instant limit = clock.instant().minus(maxIdle);
        return incidents.findActive().stream()
                .filter(incident -> incident.updatedAt().isBefore(limit))
                .map(this::expire)
                .toList();
    }

    private Incident expire(Incident stale) {
        Incident expired = lifecycle.apply(stale.id(),
                incident -> incident.expired("O incidente expirou sem uma decisão.", clock.instant()));
        journal.record(expired.id(), Actor.SYSTEM, EventType.STATUS, expired.outcome());
        chaos.reset();
        return expired;
    }
}
