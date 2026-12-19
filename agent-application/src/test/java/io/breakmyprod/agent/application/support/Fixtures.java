package io.breakmyprod.agent.application.support;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import io.breakmyprod.agent.domain.knowledge.KnowledgeKind;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import io.breakmyprod.agent.domain.patch.SourceFile;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

public final class Fixtures {

    public static final Instant NOW = Instant.parse("2026-12-18T12:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final SourceFile SOURCE =
            new SourceFile("StockTransfer", "lab/StockTransfer.java", "package shop;\nclass StockTransfer {}\n");
    public static final PatchProposal PATCH =
            new PatchProposal(SOURCE, "package shop;\nclass StockTransfer { }\n", "ordered locks");

    private Fixtures() {
    }

    public static Incident open() {
        return Incident.open(IncidentId.random(), Scenario.DEADLOCK, NOW);
    }

    public static Incident awaitingApproval(PatchProposal patch) {
        return open().diagnosed(diagnosis(RootCause.DEADLOCK, "logs"), patch, TokenUsage.NONE, NOW);
    }

    public static Diagnosis diagnosis(RootCause cause, String... citations) {
        return new Diagnosis(cause, "StockTransfer", "locks in opposite order", 0.9, List.of(citations));
    }

    public static KnowledgeDocument runbook(String id, String title) {
        return new KnowledgeDocument(id, KnowledgeKind.RUNBOOK, title, "content of " + title);
    }
}
