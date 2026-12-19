package io.breakmyprod.agent.application.incident;

import static io.breakmyprod.agent.application.support.Fixtures.CLOCK;
import static io.breakmyprod.agent.application.support.Fixtures.NOW;
import static io.breakmyprod.agent.application.support.Fixtures.PATCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.breakmyprod.agent.application.knowledge.KnowledgeService;
import io.breakmyprod.agent.application.port.out.ChaosControl;
import io.breakmyprod.agent.application.port.out.IncidentRepository;
import io.breakmyprod.agent.application.port.out.InvestigationDispatcher;
import io.breakmyprod.agent.application.port.out.PullRequestDraft;
import io.breakmyprod.agent.application.port.out.PullRequestGateway;
import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.application.shop.ShopStatusService;
import io.breakmyprod.agent.application.support.Fixtures;
import io.breakmyprod.agent.application.support.InMemoryIncidents;
import io.breakmyprod.agent.application.support.InMemoryTimeline;
import io.breakmyprod.agent.domain.evidence.SystemHealth;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.MitigationAction;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.domain.timeline.EventType;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class IncidentUseCasesTest {

    private static final URI PULL_REQUEST = URI.create("https://github.com/o/r/pull/7");

    private final InMemoryIncidents incidents = new InMemoryIncidents();
    private final InMemoryTimeline timeline = new InMemoryTimeline();
    private final IncidentLifecycle lifecycle = new IncidentLifecycle(incidents);
    private final IncidentJournal journal = new IncidentJournal(timeline, timeline, CLOCK);
    private final ChaosControl chaos = mock(ChaosControl.class);
    private final Telemetry telemetry = mock(Telemetry.class);
    private final KnowledgeService knowledge = mock(KnowledgeService.class);
    private final ShopStatusService shop = mock(ShopStatusService.class);
    private final InvestigationDispatcher dispatcher = mock(InvestigationDispatcher.class);
    private final PullRequestGateway pullRequests = mock(PullRequestGateway.class);

    private final OpenIncidentService opening =
            new OpenIncidentService(incidents, journal, dispatcher, IncidentId::random, CLOCK);
    private final RemediationService remediation =
            new RemediationService(lifecycle, journal, chaos, telemetry, knowledge, shop, CLOCK);
    private final PublishPatchService publishing = new PublishPatchService(lifecycle, journal, pullRequests, CLOCK);
    private final IncidentQueryService queries = new IncidentQueryService(incidents, timeline, lifecycle);

    @Test
    void openingStoresAnnouncesAndDispatches() {
        Incident opened = opening.open(Scenario.DEADLOCK);

        assertThat(incidents.findById(opened.id())).contains(opened);
        assertThat(timeline.broadcasted()).singleElement()
                .satisfies(event -> assertThat(event.entry().occurredAt()).isEqualTo(NOW));
        verify(dispatcher).dispatch(opened.id());
    }

    @Test
    void onlyOneIncidentRunsAtATime() {
        Incident running = opening.open(Scenario.DEADLOCK);

        LabBusyException busy = catchThrowableOfType(LabBusyException.class,
                () -> opening.open(Scenario.MEMORY_LEAK));

        assertThat(busy.activeIncident()).isEqualTo(running.id());
    }

    @Test
    void approvalAppliesTheMitigationOfTheCauseAndLearns() {
        Incident waiting = store(Fixtures.awaitingApproval(null));
        when(telemetry.health()).thenReturn(new SystemHealth(true, Map.of()));

        Incident resolved = remediation.approve(waiting.id());

        assertThat(resolved.status()).isEqualTo(IncidentStatus.RESOLVED);
        InOrder steps = inOrder(chaos, telemetry, shop);
        steps.verify(chaos).mitigate(MitigationAction.INTERRUPT_STUCK_WORKERS);
        steps.verify(telemetry).health();
        steps.verify(chaos).reset();
        steps.verify(shop).refresh();
        verify(knowledge).learnFrom(resolved);
    }

    @Test
    void aMitigationThatDoesNotHealTheSystemIsAFailure() {
        Incident waiting = store(Fixtures.awaitingApproval(null));
        when(telemetry.health()).thenReturn(new SystemHealth(false, Map.of()));

        assertThat(remediation.approve(waiting.id()).status()).isEqualTo(IncidentStatus.FAILED);
        verify(chaos).reset();
        verifyNoInteractions(knowledge);
    }

    @Test
    void aMitigationThatBreaksIsReportedAndTheLabIsReset() {
        Incident waiting = store(Fixtures.awaitingApproval(null));
        doThrow(new IllegalStateException("lab is down")).when(chaos).mitigate(any());

        assertThat(remediation.approve(waiting.id()).status()).isEqualTo(IncidentStatus.FAILED);
        assertThat(timeline.messages(EventType.ERROR)).singleElement().asString().contains("lab is down");
        verify(chaos).reset();
    }

    @Test
    void rejectionTouchesNothingButTheReset() {
        Incident waiting = store(Fixtures.awaitingApproval(null));

        assertThat(remediation.reject(waiting.id()).status()).isEqualTo(IncidentStatus.REJECTED);
        verify(chaos, never()).mitigate(any());
        verify(chaos).reset();
        verify(shop).refresh();
    }

    @Test
    void publishingSendsTheWholePatchOnce() {
        Incident waiting = store(Fixtures.awaitingApproval(PATCH));
        when(pullRequests.open(any())).thenReturn(PULL_REQUEST);

        assertThat(publishing.publish(waiting.id())).isEqualTo(PULL_REQUEST);
        assertThat(publishing.publish(waiting.id())).isEqualTo(PULL_REQUEST);

        ArgumentCaptor<PullRequestDraft> draft = ArgumentCaptor.forClass(PullRequestDraft.class);
        verify(pullRequests).open(draft.capture());
        assertThat(draft.getValue().branch()).isEqualTo("fix/incident-" + waiting.id());
        assertThat(draft.getValue().title()).isEqualTo("fix: Deadlock entre threads em StockTransfer");
        assertThat(draft.getValue().path()).isEqualTo(PATCH.original().path());
        assertThat(draft.getValue().content()).isEqualTo(PATCH.patchedContent());
        assertThat(draft.getValue().body()).contains("locks in opposite order", "ordered locks");
    }

    @Test
    void publishingNeedsAPatch() {
        Incident waiting = store(Fixtures.awaitingApproval(null));

        assertThatThrownBy(() -> publishing.publish(waiting.id())).isInstanceOf(PatchUnavailableException.class);
    }

    @Test
    void aFailedPublicationLeavesTheIncidentUntouched() {
        Incident waiting = store(Fixtures.awaitingApproval(PATCH));
        when(pullRequests.open(any())).thenThrow(new PullRequestsDisabledException());

        assertThatThrownBy(() -> publishing.publish(waiting.id())).hasMessageContaining("GITHUB_TOKEN");
        assertThat(lifecycle.require(waiting.id())).isEqualTo(waiting);
    }

    @Test
    void onlyIdleIncidentsExpire() {
        Incident idle = store(Fixtures.awaitingApproval(null));
        Duration maxIdle = Duration.ofMinutes(5);

        assertThat(expiryAt(maxIdle.minusSeconds(1), maxIdle).expireStale()).isEmpty();
        assertThat(expiryAt(maxIdle.plusSeconds(1), maxIdle).expireStale()).singleElement()
                .satisfies(expired -> assertThat(expired.status()).isEqualTo(IncidentStatus.EXPIRED));
        assertThat(lifecycle.require(idle.id()).active()).isFalse();
        verify(chaos).reset();
    }

    @Test
    void aTransitionThatLostTheRaceIsRefused() {
        IncidentRepository racing = mock(IncidentRepository.class);
        Incident incident = Fixtures.open();
        when(racing.findById(incident.id())).thenReturn(Optional.of(incident));
        IncidentLifecycle contested = new IncidentLifecycle(racing);

        assertThatThrownBy(() -> contested.apply(incident.id(), current -> current.failed("x", NOW)))
                .isInstanceOf(ConcurrentUpdateException.class);
    }

    @Test
    void queriesReadTheStoredState() {
        Incident opened = opening.open(Scenario.DEADLOCK);

        assertThat(queries.byId(opened.id())).isEqualTo(opened);
        assertThat(queries.active()).contains(opened);
        assertThat(queries.timeline(opened.id(), 0)).hasSize(1);
        assertThat(queries.timeline(opened.id(), 1)).isEmpty();
        assertThat(queries.scoreboard().investigated()).isEqualTo(1);
        assertThatThrownBy(() -> queries.byId(IncidentId.random())).isInstanceOf(IncidentNotFoundException.class);
    }

    @Test
    void pageSizeStaysWithinBounds() {
        queries.latest(0);
        assertThat(incidents.lastLimit()).isEqualTo(1);
        queries.latest(1_000);
        assertThat(incidents.lastLimit()).isEqualTo(50);
    }

    private ExpireStaleIncidentsService expiryAt(Duration elapsed, Duration maxIdle) {
        Clock later = Clock.fixed(NOW.plus(elapsed), ZoneOffset.UTC);
        return new ExpireStaleIncidentsService(incidents, lifecycle, journal, chaos, maxIdle, later);
    }

    private Incident store(Incident incident) {
        incidents.add(incident);
        return incident;
    }
}
