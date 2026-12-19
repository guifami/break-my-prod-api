package io.breakmyprod.agent.infrastructure.adapter.sse;

import io.breakmyprod.agent.application.port.in.QueryIncidentsUseCase;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.infrastructure.adapter.view.TimelineEventView;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/incidents/{id}")
public class TimelineController {

    private static final long STREAM_TIMEOUT = Duration.ofMinutes(5).toMillis();

    private final QueryIncidentsUseCase incidents;
    private final SseTimelineBroadcaster broadcaster;

    public TimelineController(QueryIncidentsUseCase incidents, SseTimelineBroadcaster broadcaster) {
        this.incidents = incidents;
        this.broadcaster = broadcaster;
    }

    @GetMapping("/timeline")
    public List<TimelineEventView> timeline(@PathVariable UUID id, @RequestParam(defaultValue = "0") long after) {
        return incidents.timeline(new IncidentId(id), after).stream().map(TimelineEventView::of).toList();
    }

    /** Live timeline. A browser that reconnects sends Last-Event-ID and receives only what it missed. */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable UUID id,
                             @RequestHeader(name = "Last-Event-ID", defaultValue = "0") long lastSeen) {
        IncidentId incident = new IncidentId(id);
        incidents.byId(incident);
        SseEmitter viewer = new SseEmitter(STREAM_TIMEOUT);
        broadcaster.subscribe(incident, viewer, () -> incidents.timeline(incident, lastSeen));
        return viewer;
    }
}
