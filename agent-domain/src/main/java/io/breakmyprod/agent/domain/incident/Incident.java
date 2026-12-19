package io.breakmyprod.agent.domain.incident;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Aggregate root. Immutable: every transition returns a new instance, and an invalid transition throws.
 *
 * <p>{@code diagnosedAt}, {@code diagnosis}, {@code patch}, {@code outcome} and {@code pullRequest} are
 * null until the incident reaches the step that produces them.
 */
public record Incident(
        IncidentId id,
        Scenario scenario,
        IncidentStatus status,
        Instant openedAt,
        Instant updatedAt,
        Instant diagnosedAt,
        Diagnosis diagnosis,
        PatchProposal patch,
        TokenUsage usage,
        String outcome,
        URI pullRequest) {

    public Incident {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(scenario, "scenario");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(openedAt, "openedAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        Objects.requireNonNull(usage, "usage");
    }

    public static Incident open(IncidentId id, Scenario scenario, Instant now) {
        return new Incident(id, scenario, IncidentStatus.INVESTIGATING, now, now, null, null, null,
                TokenUsage.NONE, null, null);
    }

    public Incident diagnosed(Diagnosis conclusion, PatchProposal proposal, TokenUsage spent, Instant now) {
        requireTransition(IncidentStatus.AWAITING_APPROVAL);
        return new Incident(id, scenario, IncidentStatus.AWAITING_APPROVAL, openedAt, now, now, conclusion,
                proposal, usage.plus(spent), null, null);
    }

    public Incident inconclusive(Diagnosis conclusion, TokenUsage spent, Instant now) {
        requireTransition(IncidentStatus.FAILED);
        return new Incident(id, scenario, IncidentStatus.FAILED, openedAt, now, now, conclusion, null,
                usage.plus(spent), "Os agentes não chegaram a uma causa com evidências suficientes.", null);
    }

    public Incident remediating(Instant now) {
        return moveTo(IncidentStatus.REMEDIATING, outcome, now);
    }

    public Incident resolved(String explanation, Instant now) {
        return moveTo(IncidentStatus.RESOLVED, explanation, now);
    }

    public Incident rejected(String explanation, Instant now) {
        return moveTo(IncidentStatus.REJECTED, explanation, now);
    }

    public Incident failed(String explanation, Instant now) {
        return moveTo(IncidentStatus.FAILED, explanation, now);
    }

    public Incident expired(String explanation, Instant now) {
        return moveTo(IncidentStatus.EXPIRED, explanation, now);
    }

    public Incident published(URI pullRequestUrl, Instant now) {
        return new Incident(id, scenario, status, openedAt, now, diagnosedAt, diagnosis, patch, usage, outcome,
                pullRequestUrl);
    }

    public boolean active() {
        return status.active();
    }

    public boolean diagnosisCorrect() {
        return findDiagnosis().map(Diagnosis::rootCause).filter(scenario.expectedCause()::equals).isPresent();
    }

    public Optional<Diagnosis> findDiagnosis() {
        return Optional.ofNullable(diagnosis);
    }

    public Optional<PatchProposal> findPatch() {
        return Optional.ofNullable(patch);
    }

    public Optional<URI> findPullRequest() {
        return Optional.ofNullable(pullRequest);
    }

    public Optional<Duration> timeToDiagnosis() {
        return Optional.ofNullable(diagnosedAt).map(instant -> Duration.between(openedAt, instant));
    }

    private Incident moveTo(IncidentStatus next, String explanation, Instant now) {
        requireTransition(next);
        return new Incident(id, scenario, next, openedAt, now, diagnosedAt, diagnosis, patch, usage, explanation,
                pullRequest);
    }

    private void requireTransition(IncidentStatus next) {
        if (!status.canMoveTo(next)) {
            throw new IllegalTransitionException(status, next);
        }
    }
}
