package io.breakmyprod.agent.infrastructure.adapter.view;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What clients see. Keeps the API stable when the domain changes. */
public record IncidentView(
        UUID id,
        Scenario scenario,
        IncidentStatus status,
        Instant openedAt,
        Instant updatedAt,
        Long secondsToDiagnosis,
        DiagnosisView diagnosis,
        PatchView patch,
        long tokens,
        String outcome,
        URI pullRequest) {

    public record DiagnosisView(RootCause rootCause, String title, String component, String summary,
                                double confidence, List<String> citations, String mitigation, boolean correct) {
    }

    public record PatchView(String path, String original, String patched, String explanation) {
    }

    public static IncidentView of(Incident incident) {
        return new IncidentView(
                incident.id().value(),
                incident.scenario(),
                incident.status(),
                incident.openedAt(),
                incident.updatedAt(),
                incident.timeToDiagnosis().map(Duration::toSeconds).orElse(null),
                incident.findDiagnosis().map(diagnosis -> view(diagnosis, incident.diagnosisCorrect())).orElse(null),
                incident.findPatch().map(IncidentView::view).orElse(null),
                incident.usage().total(),
                incident.outcome(),
                incident.pullRequest());
    }

    private static DiagnosisView view(Diagnosis diagnosis, boolean correct) {
        return new DiagnosisView(diagnosis.rootCause(), diagnosis.rootCause().title(), diagnosis.component(),
                diagnosis.summary(), diagnosis.confidence(), diagnosis.citations(),
                diagnosis.rootCause().mitigation().description(), correct);
    }

    private static PatchView view(PatchProposal patch) {
        return new PatchView(patch.original().path(), patch.original().content(), patch.patchedContent(),
                patch.explanation());
    }
}
