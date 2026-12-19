package io.breakmyprod.agent.infrastructure.adapter.view;

import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import java.time.Instant;

public record TimelineEventView(long sequence, Instant occurredAt, Actor actor, EventType type, String message) {

    public static TimelineEventView of(TimelineEvent event) {
        return new TimelineEventView(event.sequence(), event.entry().occurredAt(), event.entry().actor(),
                event.entry().type(), event.entry().message());
    }
}
