package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.timeline.TimelineEntry;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import java.util.List;

public interface TimelineStore {

    TimelineEvent append(TimelineEntry entry);

    List<TimelineEvent> findAfter(IncidentId id, long sequence);
}
