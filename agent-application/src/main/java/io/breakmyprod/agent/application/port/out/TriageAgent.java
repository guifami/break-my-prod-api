package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.evidence.EvidenceDossier;
import io.breakmyprod.agent.domain.incident.RootCause;

@FunctionalInterface
public interface TriageAgent {

    AgentReply<RootCause> triage(EvidenceDossier dossier);
}
