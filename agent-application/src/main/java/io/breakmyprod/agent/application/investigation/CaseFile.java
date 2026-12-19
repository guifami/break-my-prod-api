package io.breakmyprod.agent.application.investigation;

import io.breakmyprod.agent.application.incident.IncidentJournal;
import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.domain.evidence.Evidence;
import io.breakmyprod.agent.domain.evidence.EvidenceDossier;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import java.util.List;

/**
 * Working state of one investigation: the evidence so far and the tokens spent. It deliberately does not
 * hold the scenario, so the answer cannot leak into a prompt.
 */
class CaseFile {

    private final IncidentId id;
    private final IncidentJournal journal;
    private EvidenceDossier dossier = new EvidenceDossier(List.of());
    private TokenUsage usage = TokenUsage.NONE;

    CaseFile(IncidentId id, IncidentJournal journal) {
        this.id = id;
        this.journal = journal;
    }

    void note(Actor actor, EventType type, String message) {
        journal.record(id, actor, type, message);
    }

    void attach(List<Evidence> evidence) {
        dossier = dossier.with(evidence);
    }

    /** Accounts for the tokens and keeps whatever the agent fetched through its tools. */
    <T> T accept(Actor actor, AgentReply<T> reply) {
        usage = usage.plus(reply.usage());
        reply.gathered().forEach(item -> note(actor, EventType.TOOL_CALL, "Consultou via MCP: " + item.reference()));
        attach(reply.gathered());
        return reply.value();
    }

    EvidenceDossier dossier() {
        return dossier;
    }

    TokenUsage usage() {
        return usage;
    }
}
