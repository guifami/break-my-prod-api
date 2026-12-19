package io.breakmyprod.agent.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.incident.IllegalTransitionException;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import io.breakmyprod.agent.domain.patch.SourceFile;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class IncidentTest {

    private static final Instant START = Instant.parse("2026-12-18T12:00:00Z");
    private static final Instant LATER = START.plusSeconds(42);
    private static final TokenUsage SPENT = new TokenUsage(100, 20);
    private static final PatchProposal PATCH =
            new PatchProposal(new SourceFile("StockTransfer", "a/StockTransfer.java", "old"), "new", "why");

    private final Incident opened = Incident.open(IncidentId.random(), Scenario.DEADLOCK, START);

    @Test
    void startsUnderInvestigationWithNothingConcluded() {
        assertThat(opened.status()).isEqualTo(IncidentStatus.INVESTIGATING);
        assertThat(opened.active()).isTrue();
        assertThat(opened.findDiagnosis()).isEmpty();
        assertThat(opened.findPatch()).isEmpty();
        assertThat(opened.findPullRequest()).isEmpty();
        assertThat(opened.timeToDiagnosis()).isEmpty();
        assertThat(opened.diagnosisCorrect()).isFalse();
        assertThat(opened.usage()).isEqualTo(TokenUsage.NONE);
    }

    @Test
    void waitsForApprovalAfterADiagnosis() {
        Incident diagnosed = opened.diagnosed(diagnosis(RootCause.DEADLOCK), PATCH, SPENT, LATER);

        assertThat(diagnosed.status()).isEqualTo(IncidentStatus.AWAITING_APPROVAL);
        assertThat(diagnosed.findPatch()).contains(PATCH);
        assertThat(diagnosed.timeToDiagnosis()).contains(Duration.ofSeconds(42));
        assertThat(diagnosed.usage()).isEqualTo(SPENT);
        assertThat(diagnosed.diagnosisCorrect()).isTrue();
    }

    @Test
    void comparesTheDiagnosisWithWhatWasReallyBroken() {
        Incident wrong = opened.diagnosed(diagnosis(RootCause.MEMORY_LEAK), null, SPENT, LATER);

        assertThat(wrong.diagnosisCorrect()).isFalse();
    }

    @Test
    void followsTheHappyPathUntilThePullRequest() {
        URI url = URI.create("https://github.com/o/r/pull/1");
        Incident published = opened.diagnosed(diagnosis(RootCause.DEADLOCK), PATCH, SPENT, LATER)
                .remediating(LATER)
                .resolved("ok", LATER)
                .published(url, LATER);

        assertThat(published.status()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(published.active()).isFalse();
        assertThat(published.outcome()).isEqualTo("ok");
        assertThat(published.findPullRequest()).contains(url);
    }

    @Test
    void endsAsFailedWhenInconclusive() {
        Incident failed = opened.inconclusive(Diagnosis.unknown("?"), SPENT, LATER);

        assertThat(failed.status()).isEqualTo(IncidentStatus.FAILED);
        assertThat(failed.outcome()).isNotBlank();
        assertThat(failed.timeToDiagnosis()).isPresent();
    }

    @Test
    void canBeRejectedFailedOrExpired() {
        Incident waiting = opened.diagnosed(diagnosis(RootCause.DEADLOCK), null, SPENT, LATER);

        assertThat(waiting.rejected("no", LATER).status()).isEqualTo(IncidentStatus.REJECTED);
        assertThat(opened.failed("error", LATER).status()).isEqualTo(IncidentStatus.FAILED);
        assertThat(waiting.expired("late", LATER).status()).isEqualTo(IncidentStatus.EXPIRED);
    }

    @Test
    void refusesToSkipTheHumanApproval() {
        assertThatThrownBy(() -> opened.remediating(LATER))
                .isInstanceOf(IllegalTransitionException.class)
                .hasMessage("Incident cannot move from INVESTIGATING to REMEDIATING");
    }

    private static Diagnosis diagnosis(RootCause cause) {
        return new Diagnosis(cause, "StockTransfer", "summary", 0.8, List.of("logs"));
    }
}
