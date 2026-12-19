package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.application.port.in.QueryIncidentsUseCase;
import io.breakmyprod.agent.application.port.out.IncidentRepository;
import io.breakmyprod.agent.application.port.out.TimelineStore;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.Scoreboard;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import java.util.List;
import java.util.Optional;

public class IncidentQueryService implements QueryIncidentsUseCase {

    private static final int MAX_PAGE = 50;

    private final IncidentRepository incidents;
    private final TimelineStore timeline;
    private final IncidentLifecycle lifecycle;

    public IncidentQueryService(IncidentRepository incidents, TimelineStore timeline, IncidentLifecycle lifecycle) {
        this.incidents = incidents;
        this.timeline = timeline;
        this.lifecycle = lifecycle;
    }

    @Override
    public Incident byId(IncidentId id) {
        return lifecycle.require(id);
    }

    @Override
    public Optional<Incident> active() {
        return incidents.findActive().stream().findFirst();
    }

    @Override
    public List<Incident> latest(int limit) {
        return incidents.findLatest(Math.max(1, Math.min(limit, MAX_PAGE)));
    }

    @Override
    public List<TimelineEvent> timeline(IncidentId id, long afterSequence) {
        return timeline.findAfter(lifecycle.require(id).id(), afterSequence);
    }

    @Override
    public Scoreboard scoreboard() {
        return incidents.scoreboard();
    }
}
