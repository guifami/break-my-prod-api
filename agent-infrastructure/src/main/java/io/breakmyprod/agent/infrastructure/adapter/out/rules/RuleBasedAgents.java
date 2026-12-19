package io.breakmyprod.agent.infrastructure.adapter.out.rules;

import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.application.port.out.InvestigationBrief;
import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.diagnosis.Review;
import io.breakmyprod.agent.domain.evidence.EvidenceDossier;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import io.breakmyprod.agent.domain.patch.SourceFile;
import java.util.List;
import java.util.Optional;

/**
 * Deterministic agents. They keep the project running without an API key and take over when the free
 * quota of the language model ends. Every reply says that rules produced it.
 */
public class RuleBasedAgents {

    static final String ENGINE = "regras";
    private static final double CONFIDENCE = 0.9;

    public AgentReply<RootCause> triage(EvidenceDossier dossier) {
        return AgentReply.of(Symptom.in(dossier).map(Symptom::cause).orElse(RootCause.UNKNOWN), ENGINE);
    }

    public AgentReply<Diagnosis> investigate(InvestigationBrief brief) {
        return AgentReply.of(Symptom.in(brief.dossier())
                .map(symptom -> new Diagnosis(symptom.cause(), symptom.component(), symptom.explanation(),
                        CONFIDENCE, List.of(symptom.reference())))
                .orElseGet(() -> Diagnosis.unknown("Nenhum sintoma conhecido nas evidências.")), ENGINE);
    }

    public AgentReply<Review> review(Diagnosis diagnosis, EvidenceDossier dossier) {
        boolean confirmed = Symptom.in(dossier).map(Symptom::cause).filter(diagnosis.rootCause()::equals).isPresent();
        return AgentReply.of(confirmed
                ? Review.approve("O sintoma esperado está nas evidências.")
                : Review.refute("O sintoma esperado para esta causa não aparece nas evidências."), ENGINE);
    }

    /** Rules do not write code. Only a language model proposes patches. */
    public AgentReply<Optional<PatchProposal>> write(Diagnosis diagnosis, SourceFile source) {
        return AgentReply.of(Optional.empty(), ENGINE);
    }
}
