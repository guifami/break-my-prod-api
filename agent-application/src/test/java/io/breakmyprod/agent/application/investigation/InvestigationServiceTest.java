package io.breakmyprod.agent.application.investigation;

import static io.breakmyprod.agent.application.support.Fixtures.CLOCK;
import static io.breakmyprod.agent.application.support.Fixtures.NOW;
import static io.breakmyprod.agent.application.support.Fixtures.PATCH;
import static io.breakmyprod.agent.application.support.Fixtures.SOURCE;
import static io.breakmyprod.agent.application.support.Fixtures.diagnosis;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.breakmyprod.agent.application.incident.IncidentJournal;
import io.breakmyprod.agent.application.incident.IncidentLifecycle;
import io.breakmyprod.agent.application.port.in.SearchKnowledgeUseCase;
import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.application.port.out.ChaosControl;
import io.breakmyprod.agent.application.port.out.InvestigationBrief;
import io.breakmyprod.agent.application.port.out.InvestigatorAgent;
import io.breakmyprod.agent.application.port.out.PatchAuthorAgent;
import io.breakmyprod.agent.application.port.out.ReviewerAgent;
import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.application.port.out.TriageAgent;
import io.breakmyprod.agent.application.support.Fixtures;
import io.breakmyprod.agent.application.support.InMemoryIncidents;
import io.breakmyprod.agent.application.support.InMemoryTimeline;
import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.diagnosis.Review;
import io.breakmyprod.agent.domain.evidence.Evidence;
import io.breakmyprod.agent.domain.evidence.EvidenceSource;
import io.breakmyprod.agent.domain.evidence.SystemHealth;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import io.breakmyprod.agent.domain.knowledge.KnowledgeHit;
import io.breakmyprod.agent.domain.timeline.EventType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class InvestigationServiceTest {

    private static final TokenUsage TEN = new TokenUsage(7, 3);

    private final InMemoryIncidents incidents = new InMemoryIncidents();
    private final InMemoryTimeline timeline = new InMemoryTimeline();
    private final IncidentLifecycle lifecycle = new IncidentLifecycle(incidents);
    private final ChaosControl chaos = mock(ChaosControl.class);
    private final Telemetry telemetry = mock(Telemetry.class);
    private final SearchKnowledgeUseCase knowledge = mock(SearchKnowledgeUseCase.class);
    private final TriageAgent triage = mock(TriageAgent.class);
    private final InvestigatorAgent investigator = mock(InvestigatorAgent.class);
    private final ReviewerAgent reviewer = mock(ReviewerAgent.class);
    private final PatchAuthorAgent patchAuthor = mock(PatchAuthorAgent.class);
    private final Incident incident = Fixtures.open();

    private final InvestigationService service = new InvestigationService(lifecycle,
            new IncidentJournal(timeline, timeline, CLOCK), chaos, telemetry, new EvidenceSanitizer(500), knowledge,
            triage, new DiagnosisPanel(investigator, reviewer, 2), patchAuthor, CLOCK);

    @BeforeEach
    void aBrokenShop() {
        incidents.add(incident);
        when(telemetry.health()).thenReturn(new SystemHealth(false, Map.of("jvm.threads.deadlocked", 2.0)));
        when(telemetry.recentLogs()).thenReturn("waiting for lock, password=hunter2");
        when(telemetry.source("StockTransfer")).thenReturn(SOURCE);
        when(triage.triage(any())).thenReturn(reply(RootCause.DEADLOCK));
        when(knowledge.search(anyString(), anyInt())).thenReturn(
                List.of(new KnowledgeHit(Fixtures.runbook("runbook:deadlock", "Deadlock"), 0.9)));
        when(reviewer.review(any(), any())).thenReturn(reply(Review.approve("consistent")));
        when(patchAuthor.write(any(), any())).thenReturn(reply(Optional.of(PATCH)));
    }

    @Test
    void breaksInvestigatesAndWaitsForAHuman() {
        investigatorAnswers(diagnosis(RootCause.DEADLOCK, "metrics", "runbook:deadlock"));

        service.investigate(incident.id());

        Incident result = lifecycle.require(incident.id());
        assertThat(result.status()).isEqualTo(IncidentStatus.AWAITING_APPROVAL);
        assertThat(result.diagnosisCorrect()).isTrue();
        assertThat(result.findPatch()).contains(PATCH);
        assertThat(result.usage().total()).isEqualTo(40);
        verify(chaos).inject(Scenario.DEADLOCK);
        verify(chaos, never()).mitigate(any());
    }

    @Test
    void agentsNeverSeeSecrets() {
        investigatorAnswers(diagnosis(RootCause.DEADLOCK, "logs"));

        service.investigate(incident.id());

        assertThat(briefs(1).get(0).dossier().text()).contains("password=[REDACTED]").doesNotContain("hunter2");
    }

    @Test
    void objectionsGoBackToTheInvestigator() {
        investigatorAnswers(diagnosis(RootCause.MEMORY_LEAK, "logs"), diagnosis(RootCause.DEADLOCK, "metrics"));
        when(reviewer.review(any(), any()))
                .thenReturn(reply(Review.refute("memory is flat")), reply(Review.approve("ok")));

        service.investigate(incident.id());

        assertThat(briefs(2).get(1).objections()).containsExactly("memory is flat");
        assertThat(timeline.messages(EventType.OBJECTION)).containsExactly("memory is flat");
        assertThat(lifecycle.require(incident.id()).diagnosisCorrect()).isTrue();
    }

    @Test
    void inventedCitationsAreRefutedWithoutSpendingAReview() {
        investigatorAnswers(diagnosis(RootCause.DEADLOCK, "grafana"));

        service.investigate(incident.id());

        Incident result = lifecycle.require(incident.id());
        assertThat(result.status()).isEqualTo(IncidentStatus.FAILED);
        assertThat(result.findDiagnosis()).map(Diagnosis::rootCause).contains(RootCause.UNKNOWN);
        assertThat(timeline.messages(EventType.OBJECTION)).hasSize(2).first().asString()
                .contains("[grafana]", "[logs, metrics, runbook:deadlock]");
        verifyNoInteractions(reviewer, patchAuthor);
        verify(chaos).reset();
    }

    @Test
    void anUnknownCauseIsNotADiagnosis() {
        investigatorAnswers(Diagnosis.unknown("no idea"));

        service.investigate(incident.id());

        assertThat(lifecycle.require(incident.id()).status()).isEqualTo(IncidentStatus.FAILED);
        verifyNoInteractions(reviewer);
    }

    @Test
    void whatAToolReturnsCanBeCited() {
        Evidence dump = new Evidence("tool:get_thread_dump", EvidenceSource.TOOL, "stock-worker-1 WAITING");
        when(investigator.investigate(any())).thenReturn(new AgentReply<>(
                diagnosis(RootCause.DEADLOCK, "tool:get_thread_dump"), "model", TEN, List.of(dump)));

        service.investigate(incident.id());

        assertThat(lifecycle.require(incident.id()).status()).isEqualTo(IncidentStatus.AWAITING_APPROVAL);
        assertThat(timeline.messages(EventType.TOOL_CALL)).singleElement().asString().contains("get_thread_dump");
    }

    @Test
    void aMissingPatchDoesNotBlockTheMitigation() {
        investigatorAnswers(diagnosis(RootCause.DEADLOCK, "logs"));
        when(patchAuthor.write(any(), any())).thenReturn(reply(Optional.empty()));

        service.investigate(incident.id());

        Incident result = lifecycle.require(incident.id());
        assertThat(result.status()).isEqualTo(IncidentStatus.AWAITING_APPROVAL);
        assertThat(result.findPatch()).isEmpty();
    }

    @Test
    void aBrokenPatchAuthorDoesNotBlockTheMitigation() {
        investigatorAnswers(diagnosis(RootCause.DEADLOCK, "logs"));
        when(patchAuthor.write(any(), any())).thenThrow(new IllegalStateException("bad json"));

        service.investigate(incident.id());

        assertThat(lifecycle.require(incident.id()).status()).isEqualTo(IncidentStatus.AWAITING_APPROVAL);
        assertThat(timeline.messages(EventType.ERROR)).singleElement().asString().contains("bad json");
    }

    @Test
    void anUnreachableLabEndsTheIncident() {
        doThrow(new IllegalStateException("connection refused")).when(chaos).inject(any());

        service.investigate(incident.id());

        assertThat(lifecycle.require(incident.id()).status()).isEqualTo(IncidentStatus.FAILED);
        assertThat(timeline.messages(EventType.ERROR)).singleElement().asString().contains("connection refused");
        assertThat(timeline.messages(EventType.STATUS)).as("viewers must learn that it ended").hasSize(1);
        verify(chaos).reset();
    }

    @Test
    void anIncidentThatExpiredMeanwhileStaysExpired() {
        when(triage.triage(any())).thenAnswer(call -> {
            lifecycle.apply(incident.id(), current -> current.expired("late", NOW));
            throw new IllegalStateException("too late");
        });

        service.investigate(incident.id());

        assertThat(lifecycle.require(incident.id()).status()).isEqualTo(IncidentStatus.EXPIRED);
        verify(chaos, never()).reset();
    }

    private void investigatorAnswers(Diagnosis first, Diagnosis... next) {
        var answers = when(investigator.investigate(any())).thenReturn(reply(first));
        for (Diagnosis diagnosis : next) {
            answers = answers.thenReturn(reply(diagnosis));
        }
    }

    private List<InvestigationBrief> briefs(int count) {
        ArgumentCaptor<InvestigationBrief> briefs = ArgumentCaptor.forClass(InvestigationBrief.class);
        verify(investigator, times(count)).investigate(briefs.capture());
        return briefs.getAllValues();
    }

    private static <T> AgentReply<T> reply(T value) {
        return new AgentReply<>(value, "model", TEN, List.of());
    }
}
