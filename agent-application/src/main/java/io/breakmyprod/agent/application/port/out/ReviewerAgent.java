package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.diagnosis.Review;
import io.breakmyprod.agent.domain.evidence.EvidenceDossier;

@FunctionalInterface
public interface ReviewerAgent {

    AgentReply<Review> review(Diagnosis diagnosis, EvidenceDossier dossier);
}
