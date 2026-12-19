package io.breakmyprod.agent.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentId;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import io.breakmyprod.agent.domain.knowledge.KnowledgeHit;
import io.breakmyprod.agent.domain.knowledge.KnowledgeKind;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import io.breakmyprod.agent.domain.patch.SourceFile;
import io.breakmyprod.agent.domain.timeline.Actor;
import io.breakmyprod.agent.domain.timeline.EventType;
import io.breakmyprod.agent.domain.timeline.TimelineEntry;
import io.breakmyprod.agent.domain.timeline.TimelineEvent;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class KnowledgeAndPatchTest {

    private static final Instant NOW = Instant.EPOCH;
    private static final SourceFile SOURCE =
            new SourceFile("CartCache", "src/CartCache.java", "package shop;\n\nclass CartCache {}\n");

    @Test
    void aSourceFileIsNamedWithoutItsFolders() {
        assertThat(SOURCE.fileName()).isEqualTo("CartCache.java");
    }

    @Test
    void aCorrectAndResolvedIncidentBecomesAPostmortem() {
        KnowledgeDocument postmortem = KnowledgeDocument.postmortemOf(resolved(RootCause.MEMORY_LEAK)).orElseThrow();

        assertThat(postmortem.id()).isEqualTo("postmortem:MEMORY_LEAK");
        assertThat(postmortem.kind()).isEqualTo(KnowledgeKind.POSTMORTEM);
        assertThat(postmortem.content()).contains("CartCache", "never evicts", "Esvaziar o cache");
        assertThat(new KnowledgeHit(postmortem, 0.5).score()).isEqualTo(0.5);
    }

    @Test
    void mistakesAndUnfinishedIncidentsTeachNothing() {
        Incident open = Incident.open(IncidentId.random(), Scenario.MEMORY_LEAK, NOW);

        assertThat(KnowledgeDocument.postmortemOf(resolved(RootCause.DEADLOCK))).isEmpty();
        assertThat(KnowledgeDocument.postmortemOf(open)).isEmpty();
        assertThat(KnowledgeDocument.postmortemOf(diagnosed(RootCause.MEMORY_LEAK))).isEmpty();
    }

    @Test
    void acceptsADraftThatChangesTheSameClass() {
        PatchProposal patch = PatchProposal.from(SOURCE, "package shop;\nclass CartCache { int max; }", "limit")
                .orElseThrow();

        assertThat(patch.original()).isEqualTo(SOURCE);
        assertThat(patch.patchedContent()).endsWith("}\n");
        assertThat(patch.explanation()).isEqualTo("limit");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "package shop;\n\nclass CartCache {}",
        "package shop;\nclass Other {}",
        "package evil;\nclass CartCache {}"
    })
    void refusesADraftThatChangesNothingOrIsAnotherClass(String draft) {
        assertThat(PatchProposal.from(SOURCE, draft, "x")).isEmpty();
    }

    @Test
    void refusesAHugeDraft() {
        assertThat(PatchProposal.from(SOURCE, "package shop;\nclass CartCache {}" + "/".repeat(20_000), "x")).isEmpty();
    }

    @Test
    void timelineEventsKeepTheirEntry() {
        TimelineEntry entry = new TimelineEntry(IncidentId.random(), NOW, Actor.TRIAGE, EventType.STEP, "hello");

        assertThat(new TimelineEvent(7, entry).entry().message()).isEqualTo("hello");
    }

    private static Incident diagnosed(RootCause cause) {
        return Incident.open(IncidentId.random(), Scenario.MEMORY_LEAK, NOW).diagnosed(
                new Diagnosis(cause, "CartCache", "never evicts", 1, List.of("logs")), null, TokenUsage.NONE, NOW);
    }

    private static Incident resolved(RootCause cause) {
        return diagnosed(cause).remediating(NOW).resolved("ok", NOW);
    }
}
