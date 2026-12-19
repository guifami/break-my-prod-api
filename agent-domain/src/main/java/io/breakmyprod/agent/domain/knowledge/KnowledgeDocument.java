package io.breakmyprod.agent.domain.knowledge;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import java.util.Objects;
import java.util.Optional;

public record KnowledgeDocument(String id, KnowledgeKind kind, String title, String content) {

    public KnowledgeDocument {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(content, "content");
    }

    /**
     * Turns an incident into reusable knowledge. Only a correct diagnosis with a confirmed recovery
     * qualifies, so the agents never learn from their own mistakes. The id is per root cause: the newest
     * postmortem replaces the previous one and the knowledge base stays small.
     */
    public static Optional<KnowledgeDocument> postmortemOf(Incident incident) {
        return incident.findDiagnosis()
                .filter(diagnosis -> incident.status() == IncidentStatus.RESOLVED)
                .filter(diagnosis -> incident.diagnosisCorrect())
                .map(KnowledgeDocument::postmortem);
    }

    private static KnowledgeDocument postmortem(Diagnosis diagnosis) {
        String content = """
                Causa: %s
                Componente: %s
                Resumo: %s
                Mitigação que funcionou: %s""".formatted(
                diagnosis.rootCause().title(),
                diagnosis.component(),
                diagnosis.summary(),
                diagnosis.rootCause().mitigation().description());
        return new KnowledgeDocument("postmortem:" + diagnosis.rootCause().name(), KnowledgeKind.POSTMORTEM,
                "Postmortem: " + diagnosis.rootCause().title(), content);
    }
}
