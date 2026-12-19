package io.breakmyprod.agent.infrastructure.config;

import io.breakmyprod.agent.application.port.out.InvestigatorAgent;
import io.breakmyprod.agent.application.port.out.PatchAuthorAgent;
import io.breakmyprod.agent.application.port.out.ReviewerAgent;
import io.breakmyprod.agent.application.port.out.TriageAgent;

/** The four agents an investigation needs, whatever powers them. */
record AgentTeam(TriageAgent triage, InvestigatorAgent investigator, ReviewerAgent reviewer,
                 PatchAuthorAgent patchAuthor) {
}
