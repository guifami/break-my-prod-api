package io.breakmyprod.agent.application.investigation;

import io.breakmyprod.agent.application.incident.IncidentJournal;
import io.breakmyprod.agent.application.incident.IncidentLifecycle;
import io.breakmyprod.agent.application.port.in.InvestigateIncidentUseCase;
import io.breakmyprod.agent.application.port.in.SearchKnowledgeUseCase;
import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.application.port.out.ChaosControl;
import io.breakmyprod.agent.application.port.out.PatchAuthorAgent;
import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.application.port.out.TriageAgent;
import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.evidence.Evidence;
import io.breakmyprod.agent.domain.evidence.EvidenceSource;
import io.breakmyprod.agent.domain.evidence.SystemHealth;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.knowledge.KnowledgeHit;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

/** Runs the whole investigation, from the broken shop to a proposal waiting for a human. */
public class InvestigationService implements InvestigateIncidentUseCase {

    private static final int KNOWLEDGE_HITS = 2;

    private final IncidentLifecycle lifecycle;
    private final IncidentJournal journal;
    private final ChaosControl chaos;
    private final Telemetry telemetry;
    private final EvidenceSanitizer sanitizer;
    private final SearchKnowledgeUseCase knowledge;
    private final TriageAgent triage;
    private final DiagnosisPanel panel;
    private final PatchAuthorAgent patchAuthor;
    private final Clock clock;

    public InvestigationService(IncidentLifecycle lifecycle, IncidentJournal journal, ChaosControl chaos,
                                Telemetry telemetry, EvidenceSanitizer sanitizer, SearchKnowledgeUseCase knowledge,
                                TriageAgent triage, DiagnosisPanel panel, PatchAuthorAgent patchAuthor, Clock clock) {
        this.lifecycle = lifecycle;
        this.journal = journal;
        this.chaos = chaos;
        this.telemetry = telemetry;
        this.sanitizer = sanitizer;
        this.knowledge = knowledge;
        this.triage = triage;
        this.panel = panel;
        this.patchAuthor = patchAuthor;
        this.clock = clock;
    }

    @Override
    public void investigate(IncidentId id) {
        try {
            chaos.inject(lifecycle.require(id).scenario());
            run(id, new CaseFile(id, journal));
        } catch (RuntimeException failure) {
            abort(id, failure);
        }
    }

    private void run(IncidentId id, CaseFile file) {
        collectTelemetry(file);
        RootCause hypothesis = classify(file);
        consultKnowledge(file, hypothesis);
        Diagnosis diagnosis = panel.deliberate(file, hypothesis);
        if (diagnosis.rootCause().identified()) {
            propose(id, file, diagnosis);
        } else {
            giveUp(id, file, diagnosis);
        }
    }

    private void collectTelemetry(CaseFile file) {
        SystemHealth health = telemetry.health();
        file.attach(List.of(
                new Evidence("metrics", EvidenceSource.METRICS, sanitizer.sanitize(health.describe())),
                new Evidence("logs", EvidenceSource.LOGS, sanitizer.sanitize(telemetry.recentLogs()))));
        file.note(Actor.SYSTEM, EventType.EVIDENCE, "Métricas e logs da loja coletados por MCP.");
    }

    private RootCause classify(CaseFile file) {
        AgentReply<RootCause> reply = triage.triage(file.dossier());
        RootCause hypothesis = file.accept(Actor.TRIAGE, reply);
        file.note(Actor.TRIAGE, EventType.STEP,
                "Primeira hipótese: %s (%s)".formatted(hypothesis.title(), reply.engine()));
        return hypothesis;
    }

    private void consultKnowledge(CaseFile file, RootCause hypothesis) {
        List<KnowledgeHit> hits = knowledge.search(hypothesis.title() + " " + file.dossier().text(), KNOWLEDGE_HITS);
        file.attach(hits.stream().map(KnowledgeHit::document)
                .map(document -> new Evidence(document.id(), EvidenceSource.KNOWLEDGE,
                        sanitizer.sanitize(document.content())))
                .toList());
        hits.forEach(hit -> file.note(Actor.LIBRARIAN, EventType.EVIDENCE,
                "Encontrou: %s (relevância %.0f%%)".formatted(hit.document().title(), hit.score() * 100)));
    }

    private void propose(IncidentId id, CaseFile file, Diagnosis diagnosis) {
        PatchProposal patch = writePatch(file, diagnosis).orElse(null);
        lifecycle.apply(id, incident -> incident.diagnosed(diagnosis, patch, file.usage(), clock.instant()));
        file.note(Actor.SYSTEM, EventType.STATUS,
                "Aguardando aprovação humana para: " + diagnosis.rootCause().mitigation().description());
    }

    /** A missing patch does not block the mitigation, so a failure here is reported and tolerated. */
    private Optional<PatchProposal> writePatch(CaseFile file, Diagnosis diagnosis) {
        try {
            Optional<PatchProposal> patch = file.accept(Actor.FIXER,
                    patchAuthor.write(diagnosis, telemetry.source(diagnosis.component())));
            file.note(Actor.FIXER, EventType.PATCH, patch
                    .map(proposal -> "Escreveu uma correção para " + proposal.original().fileName())
                    .orElse("Não propôs mudança de código para este incidente."));
            return patch;
        } catch (RuntimeException failure) {
            file.note(Actor.FIXER, EventType.ERROR, "Não conseguiu escrever a correção: " + failure.getMessage());
            return Optional.empty();
        }
    }

    private void giveUp(IncidentId id, CaseFile file, Diagnosis diagnosis) {
        Incident failed = lifecycle.apply(id,
                incident -> incident.inconclusive(diagnosis, file.usage(), clock.instant()));
        file.note(Actor.SYSTEM, EventType.STATUS, failed.outcome());
        chaos.reset();
    }

    /** The incident may have expired meanwhile. In that case there is nothing left to close. */
    private void abort(IncidentId id, RuntimeException failure) {
        journal.record(id, Actor.SYSTEM, EventType.ERROR, "A investigação parou: " + failure.getMessage());
        if (lifecycle.require(id).active()) {
            Incident failed = lifecycle.apply(id, incident -> incident.failed(
                    "A investigação foi interrompida por um erro.", clock.instant()));
            journal.record(id, Actor.SYSTEM, EventType.STATUS, failed.outcome());
            chaos.reset();
        }
    }
}
