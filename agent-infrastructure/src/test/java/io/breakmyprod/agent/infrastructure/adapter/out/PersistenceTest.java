package io.breakmyprod.agent.infrastructure.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.domain.incident.Scoreboard;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import io.breakmyprod.agent.domain.patch.SourceFile;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import io.breakmyprod.agent.domain.timeline.TimelineEntry;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import io.breakmyprod.agent.infrastructure.adapter.out.persistence.JdbcIncidentRepository;
import io.breakmyprod.agent.infrastructure.adapter.out.persistence.JdbcTimelineStore;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import tools.jackson.databind.json.JsonMapper;

class PersistenceTest {

    private static final Instant START = Instant.parse("2026-12-18T12:00:00Z");

    private JdbcIncidentRepository incidents;
    private JdbcTimelineStore timeline;

    @BeforeEach
    void freshDatabase() {
        DriverManagerDataSource database =
                new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        Flyway.configure().dataSource(database).load().migrate();
        JdbcClient jdbc = JdbcClient.create(database);
        incidents = new JdbcIncidentRepository(jdbc, JsonMapper.builder().build());
        timeline = new JdbcTimelineStore(jdbc);
    }

    @Test
    void readsBackExactlyWhatWasStored() {
        Incident incident = diagnosed(RootCause.DEADLOCK, 4).remediating(START).resolved("ok", START)
                .published(URI.create("https://github.com/o/r/pull/1"), START);

        incidents.add(incident);

        assertThat(incidents.findById(incident.id())).contains(incident);
        assertThat(incidents.findById(IncidentId.random())).isEmpty();
    }

    @Test
    void replacesOnlyWhileTheStatusIsTheExpectedOne() {
        Incident opened = open(0);
        incidents.add(opened);
        Incident failed = opened.failed("x", START);

        assertThat(incidents.replace(IncidentStatus.INVESTIGATING, failed)).isTrue();
        assertThat(incidents.replace(IncidentStatus.INVESTIGATING, failed)).isFalse();
        assertThat(incidents.findById(opened.id())).contains(failed);
    }

    @Test
    void listsNewestFirstAndFiltersByStatus() {
        Incident older = open(0).failed("x", START);
        Incident newer = open(60);
        Incident resolved = diagnosed(RootCause.DEADLOCK, 4).remediating(START).resolved("ok", START);
        List.of(older, newer, resolved).forEach(incidents::add);

        assertThat(incidents.findLatest(1)).containsExactly(newer);
        assertThat(incidents.findLatest(10)).hasSize(3);
        assertThat(incidents.findActive()).containsExactly(newer);
        assertThat(incidents.findResolved(10)).containsExactly(resolved);
    }

    @Test
    void scoresOnlyFinishedInvestigations() {
        assertThat(incidents.scoreboard()).isEqualTo(new Scoreboard(0, 0, 0, 0, 0));

        incidents.add(open(0));
        incidents.add(diagnosed(RootCause.DEADLOCK, 4).remediating(START).resolved("ok", START));
        incidents.add(diagnosed(RootCause.MEMORY_LEAK, 8));

        assertThat(incidents.scoreboard()).isEqualTo(new Scoreboard(2, 1, 1, 6, 30));
    }

    @Test
    void eventsKeepTheirOrderAndCanBeResumed() {
        Incident incident = open(0);
        incidents.add(incident);
        TimelineEvent first = timeline.append(entry(incident, "first"));
        TimelineEvent second = timeline.append(entry(incident, "second"));

        assertThat(timeline.findAfter(incident.id(), 0)).containsExactly(first, second);
        assertThat(timeline.findAfter(incident.id(), first.sequence())).containsExactly(second);
        assertThat(timeline.findAfter(IncidentId.random(), 0)).isEmpty();
    }

    private static TimelineEntry entry(Incident incident, String message) {
        return new TimelineEntry(incident.id(), START, Actor.SYSTEM, EventType.STEP, message);
    }

    private static Incident open(int secondsLater) {
        return Incident.open(IncidentId.random(), Scenario.DEADLOCK, START.plusSeconds(secondsLater));
    }

    private static Incident diagnosed(RootCause cause, int seconds) {
        SourceFile source = new SourceFile("StockTransfer", "a/StockTransfer.java", "old");
        return open(0).diagnosed(new Diagnosis(cause, "StockTransfer", "why", 0.9, List.of("logs")),
                new PatchProposal(source, "new", "what"), new TokenUsage(10, 5), START.plusSeconds(seconds));
    }
}
