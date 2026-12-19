package io.breakmyprod.agent.infrastructure.adapter.sse;

import io.breakmyprod.agent.application.port.out.TimelineBroadcaster;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import io.breakmyprod.agent.infrastructure.adapter.view.TimelineEventView;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Pushes events to everyone watching an incident. */
@Component
public class SseTimelineBroadcaster implements TimelineBroadcaster {

    private final Map<IncidentId, List<SseEmitter>> viewers = new ConcurrentHashMap<>();

    /**
     * Registers the viewer before reading what it missed, so no event falls in between. A client may get an
     * event twice and drops it by id.
     */
    public void subscribe(IncidentId id, SseEmitter viewer, Supplier<List<TimelineEvent>> missed) {
        viewers.computeIfAbsent(id, key -> new CopyOnWriteArrayList<>()).add(viewer);
        viewer.onCompletion(() -> remove(id, viewer));
        missed.get().forEach(event -> send(viewer, event));
    }

    @Override
    public void broadcast(TimelineEvent event) {
        viewers.getOrDefault(event.entry().incidentId(), List.of()).forEach(viewer -> send(viewer, event));
    }

    int viewersOf(IncidentId id) {
        return viewers.getOrDefault(id, List.of()).size();
    }

    private void send(SseEmitter viewer, TimelineEvent event) {
        try {
            viewer.send(SseEmitter.event().id(String.valueOf(event.sequence())).name("timeline")
                    .data(TimelineEventView.of(event)));
        } catch (IOException | IllegalStateException gone) {
            remove(event.entry().incidentId(), viewer);
        }
    }

    private void remove(IncidentId id, SseEmitter viewer) {
        viewers.computeIfPresent(id, (key, watching) -> {
            watching.remove(viewer);
            return watching.isEmpty() ? null : watching;
        });
    }
}
