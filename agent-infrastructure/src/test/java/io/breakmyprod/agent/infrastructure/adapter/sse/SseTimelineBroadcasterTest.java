package io.breakmyprod.agent.infrastructure.adapter.sse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import io.breakmyprod.agent.domain.timeline.TimelineEntry;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class SseTimelineBroadcasterTest {

    private final SseTimelineBroadcaster broadcaster = new SseTimelineBroadcaster();
    private final IncidentId incident = IncidentId.random();
    private final SseEmitter viewer = mock(SseEmitter.class);
    private final SseEmitter other = mock(SseEmitter.class);

    @Test
    void replaysWhatWasMissedAndThenFollowsLive() throws IOException {
        broadcaster.subscribe(incident, viewer, () -> List.of(event(incident, 1), event(incident, 2)));

        broadcaster.broadcast(event(incident, 3));
        broadcaster.broadcast(event(IncidentId.random(), 4));

        verify(viewer, times(3)).send(any(SseEmitter.SseEventBuilder.class));
    }

    @Test
    void forgetsAViewerThatLeft() throws IOException {
        broadcaster.subscribe(incident, viewer, List::of);
        broadcaster.subscribe(incident, other, List::of);
        doThrow(new IOException("closed")).when(viewer).send(any(SseEmitter.SseEventBuilder.class));

        broadcaster.broadcast(event(incident, 1));
        assertThat(broadcaster.viewersOf(incident)).isEqualTo(1);

        ArgumentCaptor<Runnable> completion = ArgumentCaptor.forClass(Runnable.class);
        verify(other).onCompletion(completion.capture());
        completion.getValue().run();
        assertThat(broadcaster.viewersOf(incident)).isZero();
    }

    private static TimelineEvent event(IncidentId id, long sequence) {
        return new TimelineEvent(sequence,
                new TimelineEntry(id, Instant.EPOCH, Actor.SYSTEM, EventType.STEP, "message"));
    }
}
