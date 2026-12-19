package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.evidence.EvidenceDossier;
import io.breakmyprod.agent.domain.incident.RootCause;
import java.util.List;

/** What the investigator receives: the evidence, a first guess and what the reviewer has already refuted. */
public record InvestigationBrief(EvidenceDossier dossier, RootCause hypothesis, List<String> objections) {

    public InvestigationBrief {
        objections = List.copyOf(objections);
    }
}
