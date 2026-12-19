package io.breakmyprod.agent.domain.timeline;

import io.breakmyprod.agent.domain.incident.IncidentId;
import java.time.Instant;
import java.util.Objects;

/** Something that happened in an incident and has not been stored yet. */
public record TimelineEntry(IncidentId incidentId, Instant occurredAt, Actor actor, EventType type, String message) {

    public TimelineEntry {
        Objects.requireNonNull(incidentId, "incidentId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(message, "message");
    }
}
