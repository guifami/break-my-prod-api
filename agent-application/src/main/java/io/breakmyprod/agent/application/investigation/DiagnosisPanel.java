package io.breakmyprod.agent.application.investigation;

import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.application.port.out.InvestigationBrief;
import io.breakmyprod.agent.application.port.out.InvestigatorAgent;
import io.breakmyprod.agent.application.port.out.ReviewerAgent;
import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.diagnosis.Review;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import java.util.ArrayList;
import java.util.List;

/** One agent proposes, another tries to refute. Objections go back to the first until the rounds run out. */
public class DiagnosisPanel {

    private final InvestigatorAgent investigator;
    private final ReviewerAgent reviewer;
    private final int maxRounds;

    public DiagnosisPanel(InvestigatorAgent investigator, ReviewerAgent reviewer, int maxRounds) {
        this.investigator = investigator;
        this.reviewer = reviewer;
        this.maxRounds = maxRounds;
    }

    Diagnosis deliberate(CaseFile file, RootCause hypothesis) {
        List<String> objections = new ArrayList<>();
        for (int round = 1; round <= maxRounds; round++) {
            Diagnosis diagnosis = propose(file, new InvestigationBrief(file.dossier(), hypothesis, objections));
            Review review = challenge(file, diagnosis);
            if (review.approved()) {
                file.note(Actor.REVIEWER, EventType.STEP, "Aprovou o diagnóstico: " + review.critique());
                return diagnosis;
            }
            file.note(Actor.REVIEWER, EventType.OBJECTION, review.critique());
            objections.add(review.critique());
        }
        return Diagnosis.unknown("Nenhum diagnóstico resistiu à revisão em %d rodadas.".formatted(maxRounds));
    }

    private Diagnosis propose(CaseFile file, InvestigationBrief brief) {
        AgentReply<Diagnosis> reply = investigator.investigate(brief);
        Diagnosis diagnosis = file.accept(Actor.INVESTIGATOR, reply);
        file.note(Actor.INVESTIGATOR, EventType.DIAGNOSIS, "%s (confiança %.0f%%, %s): %s".formatted(
                diagnosis.rootCause().title(), diagnosis.confidence() * 100, reply.engine(), diagnosis.summary()));
        return diagnosis;
    }

    /** Cheap objective checks come first. The reviewer agent only sees diagnoses that cite real evidence. */
    private Review challenge(CaseFile file, Diagnosis diagnosis) {
        if (!diagnosis.rootCause().identified()) {
            return Review.refute("Nenhuma causa foi apontada.");
        }
        if (!file.dossier().supports(diagnosis)) {
            return Review.refute("As citações %s não existem no dossiê. Fontes válidas: %s".formatted(
                    diagnosis.citations(), file.dossier().references().stream().sorted().toList()));
        }
        return file.accept(Actor.REVIEWER, reviewer.review(diagnosis, file.dossier()));
    }
}
