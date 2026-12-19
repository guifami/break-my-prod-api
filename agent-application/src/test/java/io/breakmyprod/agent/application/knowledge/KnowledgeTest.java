package io.breakmyprod.agent.application.knowledge;

import static io.breakmyprod.agent.application.support.Fixtures.NOW;
import static io.breakmyprod.agent.application.support.Fixtures.runbook;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.application.port.out.KnowledgeIndex;
import io.breakmyprod.agent.application.port.out.KnowledgeSearcher;
import io.breakmyprod.agent.application.port.out.RunbookSource;
import io.breakmyprod.agent.application.support.Fixtures;
import io.breakmyprod.agent.application.support.InMemoryIncidents;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.TokenUsage;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import io.breakmyprod.agent.domain.knowledge.KnowledgeHit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class KnowledgeTest {

    private static final KnowledgeDocument DEADLOCK = runbook("a", "Deadlock entre threads");
    private static final KnowledgeDocument DISK = runbook("b", "Disco cheio");
    private static final KnowledgeDocument UNTITLED = runbook("c", "??");

    private final KnowledgeSearcher semantic = mock(KnowledgeSearcher.class);
    private final KnowledgeSearcher keywords = mock(KnowledgeSearcher.class);
    private final KnowledgeIndex index = mock(KnowledgeIndex.class);
    private final RunbookSource runbooks = mock(RunbookSource.class);
    private final InMemoryIncidents incidents = new InMemoryIncidents();
    private final HybridRetriever retriever = new HybridRetriever(List.of(semantic, keywords));
    private final KnowledgeService service = new KnowledgeService(retriever, List.of(index), runbooks, incidents);

    @Test
    void aDocumentFoundByBothSearchesWins() {
        when(semantic.search(anyString(), anyInt())).thenReturn(List.of(UNTITLED, DEADLOCK));
        when(keywords.search(anyString(), anyInt())).thenReturn(List.of(DEADLOCK));

        List<KnowledgeHit> hits = service.search("qualquer coisa", 5);

        assertThat(hits).extracting(KnowledgeHit::document).containsExactly(DEADLOCK, UNTITLED);
    }

    @Test
    void theTitleBreaksTies() {
        when(semantic.search(anyString(), anyInt())).thenReturn(List.of(DISK));
        when(keywords.search(anyString(), anyInt())).thenReturn(List.of(DEADLOCK));

        assertThat(service.search("DEADLOCK nas threads", 1)).extracting(KnowledgeHit::document)
                .containsExactly(DEADLOCK);
    }

    @Test
    void aPerfectMatchScoresOne() {
        when(semantic.search(anyString(), anyInt())).thenReturn(List.of(DISK));
        when(keywords.search(anyString(), anyInt())).thenReturn(List.of(DISK));

        assertThat(service.search("disco cheio", 1).get(0).score()).isBetween(0.999, 1.001);
    }

    @Test
    void loadingIndexesRunbooksAndWhatWasLearned() {
        when(runbooks.load()).thenReturn(List.of(DEADLOCK, DISK));
        incidents.add(resolved());
        incidents.add(resolved());

        assertThat(service.load()).isEqualTo(3);
        assertThat(indexed()).extracting(KnowledgeDocument::id)
                .containsExactlyInAnyOrder("a", "b", "postmortem:DEADLOCK");
    }

    @Test
    void learnsOnlyFromSolvedIncidents() {
        service.learnFrom(Fixtures.open());
        verify(index, never()).index(any());

        service.learnFrom(resolved());
        assertThat(indexed()).extracting(KnowledgeDocument::id).containsExactly("postmortem:DEADLOCK");
    }

    @Test
    void termsIgnoreCaseAccentsAndShortWords() {
        assertThat(TextTerms.of("A Conexão do POOL caiu!")).containsExactly("conexao", "pool", "caiu");
    }

    @Test
    void aReplyWithoutModelCostsNothing() {
        assertThat(AgentReply.of("x", "rules").usage()).isEqualTo(TokenUsage.NONE);
    }

    @SuppressWarnings("unchecked")
    private List<KnowledgeDocument> indexed() {
        ArgumentCaptor<List<KnowledgeDocument>> documents = ArgumentCaptor.forClass(List.class);
        verify(index).index(documents.capture());
        return documents.getValue();
    }

    private static Incident resolved() {
        return Fixtures.awaitingApproval(null).remediating(NOW).resolved("ok", NOW);
    }
}
