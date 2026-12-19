package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.application.port.in.OpenIncidentUseCase;
import io.breakmyprod.agent.application.port.out.IncidentRepository;
import io.breakmyprod.agent.application.port.out.InvestigationDispatcher;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import java.time.Clock;
import java.util.function.Supplier;

public class OpenIncidentService implements OpenIncidentUseCase {

    private final IncidentRepository incidents;
    private final IncidentJournal journal;
    private final InvestigationDispatcher dispatcher;
    private final Supplier<IncidentId> ids;
    private final Clock clock;

    public OpenIncidentService(IncidentRepository incidents, IncidentJournal journal,
                               InvestigationDispatcher dispatcher, Supplier<IncidentId> ids, Clock clock) {
        this.incidents = incidents;
        this.journal = journal;
        this.dispatcher = dispatcher;
        this.ids = ids;
        this.clock = clock;
    }

    /** Synchronized because the lab is a single shared machine: two visitors cannot break it at once. */
    @Override
    public synchronized Incident open(Scenario scenario) {
        incidents.findActive().stream().findFirst().ifPresent(active -> {
            throw new LabBusyException(active.id());
        });
        Incident incident = Incident.open(ids.get(), scenario, clock.instant());
        incidents.add(incident);
        journal.record(incident.id(), Actor.VISITOR, EventType.STATUS,
                "Quebrou a produção: " + scenario.expectedCause().title());
        dispatcher.dispatch(incident.id());
        return incident;
    }
}
