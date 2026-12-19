package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;

@FunctionalInterface
public interface InvestigatorAgent {

    AgentReply<Diagnosis> investigate(InvestigationBrief brief);
}
