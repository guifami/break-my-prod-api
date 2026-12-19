package io.breakmyprod.agent.infrastructure.adapter.out.persistence;

import io.breakmyprod.agent.application.port.out.TimelineStore;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import io.breakmyprod.agent.domain.timeline.TimelineEntry;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import java.sql.Timestamp;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTimelineStore implements TimelineStore {

    private final JdbcClient jdbc;

    public JdbcTimelineStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public TimelineEvent append(TimelineEntry entry) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO timeline_event (incident_id, occurred_at, actor, event_type, message)
                VALUES (:incidentId, :occurredAt, :actor, :type, :message)
                """)
                .param("incidentId", entry.incidentId().value())
                .param("occurredAt", Timestamp.from(entry.occurredAt()))
                .param("actor", entry.actor().name())
                .param("type", entry.type().name())
                .param("message", entry.message())
                .update(key, "seq");
        return new TimelineEvent(key.getKeyAs(Long.class), entry);
    }

    @Override
    public List<TimelineEvent> findAfter(IncidentId id, long sequence) {
        return jdbc.sql("""
                SELECT seq, occurred_at, actor, event_type, message
                FROM timeline_event
                WHERE incident_id = :id AND seq > :sequence
                ORDER BY seq
                """)
                .param("id", id.value())
                .param("sequence", sequence)
                .query((row, index) -> new TimelineEvent(row.getLong("seq"), new TimelineEntry(id,
                        row.getTimestamp("occurred_at").toInstant(),
                        Actor.valueOf(row.getString("actor")),
                        EventType.valueOf(row.getString("event_type")),
                        row.getString("message"))))
                .list();
    }
}
