package io.breakmyprod.agent.application.support;

import io.breakmyprod.agent.application.port.out.TimelineBroadcaster;
import io.breakmyprod.agent.application.port.out.TimelineStore;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.timeline.EventType;
import io.breakmyprod.agent.domain.timeline.TimelineEntry;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import java.util.ArrayList;
import java.util.List;

public class InMemoryTimeline implements TimelineStore, TimelineBroadcaster {

    private final List<TimelineEvent> stored = new ArrayList<>();
    private final List<TimelineEvent> broadcast = new ArrayList<>();

    @Override
    public TimelineEvent append(TimelineEntry entry) {
        TimelineEvent event = new TimelineEvent(stored.size() + 1L, entry);
        stored.add(event);
        return event;
    }

    @Override
    public List<TimelineEvent> findAfter(IncidentId id, long sequence) {
        return stored.stream()
                .filter(event -> event.entry().incidentId().equals(id) && event.sequence() > sequence)
                .toList();
    }

    @Override
    public void broadcast(TimelineEvent event) {
        broadcast.add(event);
    }

    public List<TimelineEvent> broadcasted() {
        return broadcast;
    }

    public List<String> messages(EventType type) {
        return stored.stream().map(TimelineEvent::entry).filter(entry -> entry.type() == type)
                .map(TimelineEntry::message).toList();
    }
}
