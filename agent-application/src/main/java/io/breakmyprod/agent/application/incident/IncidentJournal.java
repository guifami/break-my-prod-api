package io.breakmyprod.agent.application.incident;

import io.breakmyprod.agent.application.port.out.TimelineBroadcaster;
import io.breakmyprod.agent.application.port.out.TimelineStore;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import io.breakmyprod.agent.domain.timeline.TimelineEntry;
import java.time.Clock;

/** Stores each step first and broadcasts it after, so a live viewer never sees something that can be lost. */
public class IncidentJournal {

    private final TimelineStore store;
    private final TimelineBroadcaster broadcaster;
    private final Clock clock;

    public IncidentJournal(TimelineStore store, TimelineBroadcaster broadcaster, Clock clock) {
        this.store = store;
        this.broadcaster = broadcaster;
        this.clock = clock;
    }

    public void record(IncidentId id, Actor actor, EventType type, String message) {
        broadcaster.broadcast(store.append(new TimelineEntry(id, clock.instant(), actor, type, message)));
    }
}
