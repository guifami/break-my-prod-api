package io.breakmyprod.agent.infrastructure.adapter.out.persistence;

import io.breakmyprod.agent.application.port.out.IncidentRepository;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.Scoreboard;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Stores the aggregate as a JSON document, plus the few columns that queries need. */
@Repository
public class JdbcIncidentRepository implements IncidentRepository {

    private static final double MILLIS_PER_SECOND = 1000.0;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public JdbcIncidentRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public void add(Incident incident) {
        bind("""
                INSERT INTO incident (id, status, opened_at, correct, seconds_to_diagnosis, tokens, document)
                VALUES (:id, :status, :openedAt, :correct, :seconds, :tokens, :document)
                """, incident)
                .param("openedAt", Timestamp.from(incident.openedAt()))
                .update();
    }

    @Override
    public boolean replace(IncidentStatus expected, Incident next) {
        return bind("""
                UPDATE incident
                SET status = :status, correct = :correct, seconds_to_diagnosis = :seconds, tokens = :tokens,
                    document = :document
                WHERE id = :id AND status = :expected
                """, next)
                .param("expected", expected.name())
                .update() == 1;
    }

    @Override
    public Optional<Incident> findById(IncidentId id) {
        return jdbc.sql("SELECT document FROM incident WHERE id = :id")
                .param("id", id.value())
                .query(String.class)
                .optional()
                .map(this::read);
    }

    @Override
    public List<Incident> findActive() {
        return findByStatus(IncidentStatus.activeStatuses(), Integer.MAX_VALUE);
    }

    @Override
    public List<Incident> findLatest(int limit) {
        return findByStatus(Set.of(IncidentStatus.values()), limit);
    }

    @Override
    public List<Incident> findResolved(int limit) {
        return findByStatus(Set.of(IncidentStatus.RESOLVED), limit);
    }

    @Override
    public Scoreboard scoreboard() {
        return jdbc.sql("""
                SELECT COUNT(seconds_to_diagnosis) AS investigated,
                       COALESCE(SUM(CASE WHEN correct THEN 1 ELSE 0 END), 0) AS correct_count,
                       COALESCE(SUM(CASE WHEN status = 'RESOLVED' THEN 1 ELSE 0 END), 0) AS resolved,
                       COALESCE(AVG(seconds_to_diagnosis), 0) AS average_seconds,
                       COALESCE(SUM(tokens), 0) AS tokens
                FROM incident
                """)
                .query((row, index) -> new Scoreboard(row.getLong("investigated"), row.getLong("correct_count"),
                        row.getLong("resolved"), row.getDouble("average_seconds"), row.getLong("tokens")))
                .single();
    }

    private JdbcClient.StatementSpec bind(String sql, Incident incident) {
        return jdbc.sql(sql)
                .param("id", incident.id().value())
                .param("status", incident.status().name())
                .param("correct", incident.diagnosisCorrect())
                .param("seconds", incident.timeToDiagnosis().map(JdbcIncidentRepository::seconds).orElse(null))
                .param("tokens", incident.usage().total())
                .param("document", json.writeValueAsString(incident));
    }

    private List<Incident> findByStatus(Set<IncidentStatus> statuses, int limit) {
        return jdbc.sql("""
                SELECT document FROM incident WHERE status IN (:statuses) ORDER BY opened_at DESC LIMIT :limit
                """)
                .param("statuses", statuses.stream().map(Enum::name).collect(Collectors.toSet()))
                .param("limit", limit)
                .query(String.class)
                .list().stream()
                .map(this::read)
                .toList();
    }

    private Incident read(String document) {
        return json.readValue(document, Incident.class);
    }

    private static Double seconds(Duration duration) {
        return duration.toMillis() / MILLIS_PER_SECOND;
    }
}
