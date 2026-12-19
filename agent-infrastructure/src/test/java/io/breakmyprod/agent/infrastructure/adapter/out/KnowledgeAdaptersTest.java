package io.breakmyprod.agent.infrastructure.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.breakmyprod.agent.application.port.out.KnowledgeSearcher;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import io.breakmyprod.agent.domain.knowledge.KnowledgeKind;
import io.breakmyprod.agent.infrastructure.adapter.out.knowledge.Bm25KnowledgeBase;
import io.breakmyprod.agent.infrastructure.adapter.out.knowledge.MarkdownRunbookSource;
import io.breakmyprod.agent.infrastructure.adapter.out.knowledge.VectorKnowledgeBase;
import io.breakmyprod.agent.infrastructure.support.BagOfWordsEmbedding;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

class KnowledgeAdaptersTest {

    private static final KnowledgeDocument DEADLOCK = new KnowledgeDocument("runbook:deadlock", KnowledgeKind.RUNBOOK,
            "Deadlock entre threads", "Duas threads esperam o lock uma da outra");
    private static final KnowledgeDocument DISK = new KnowledgeDocument("runbook:disk", KnowledgeKind.RUNBOOK,
            "Disco cheio", "Falha ao gravar arquivos de log");

    private final Bm25KnowledgeBase keywords = new Bm25KnowledgeBase();
    private final VectorKnowledgeBase semantic =
            new VectorKnowledgeBase(SimpleVectorStore.builder(new BagOfWordsEmbedding()).build());

    @Test
    void bothSearchesPutTheRelevantDocumentFirst() {
        keywords.index(List.of(DEADLOCK, DISK));
        semantic.index(List.of(DEADLOCK, DISK));

        for (KnowledgeSearcher searcher : List.of(keywords, semantic)) {
            assertThat(searcher.search("threads esperam um lock", 1)).containsExactly(DEADLOCK);
        }
    }

    @Test
    void indexingAgainReplacesTheDocument() {
        KnowledgeDocument updated = new KnowledgeDocument(DISK.id(), DISK.kind(), DISK.title(), "Partition is full");
        keywords.index(List.of(DISK));
        keywords.index(List.of(updated));
        semantic.index(List.of(DISK));
        semantic.index(List.of(updated));

        assertThat(keywords.search("partition", 5)).containsExactly(updated);
        assertThat(semantic.search("partition", 5)).containsExactly(updated);
    }

    @Test
    void semanticSearchCatchesUpAfterTheEmbeddingsFail() {
        AtomicBoolean down = new AtomicBoolean(true);
        VectorKnowledgeBase flaky = new VectorKnowledgeBase(SimpleVectorStore.builder(new BagOfWordsEmbedding() {
            @Override
            public float[] embed(Document document) {
                if (down.get()) {
                    throw new IllegalStateException("quota exceeded");
                }
                return super.embed(document);
            }
        }).build());

        flaky.index(List.of(DEADLOCK));
        assertThat(flaky.search("threads esperam um lock", 1)).isEmpty();

        down.set(false);
        assertThat(flaky.search("threads esperam um lock", 1)).containsExactly(DEADLOCK);
    }

    @Test
    void keywordsIgnoreDocumentsWithoutAnyTerm() {
        assertThat(keywords.search("lock", 5)).isEmpty();
        keywords.index(List.of(DEADLOCK, DISK));

        assertThat(keywords.search("lock", 5)).containsExactly(DEADLOCK);
        assertThat(keywords.search("kubernetes", 5)).isEmpty();
    }

    @Test
    void loadsTheRealRunbooks() {
        List<KnowledgeDocument> runbooks =
                new MarkdownRunbookSource(new PathMatchingResourcePatternResolver()).load();

        assertThat(runbooks).hasSize(8).extracting(KnowledgeDocument::id).contains("runbook:deadlock-entre-threads");
        assertThat(runbooks).allSatisfy(runbook -> {
            assertThat(runbook.title()).isNotBlank().doesNotStartWith("#");
            assertThat(runbook.content()).contains("Sintomas:", "Mitigação:", "Correção definitiva:");
        });
    }

    @Test
    void unreadableRunbooksStopTheStart() throws IOException {
        ResourcePatternResolver resources = mock(ResourcePatternResolver.class);
        Resource broken = mock(Resource.class);
        when(broken.getContentAsString(any())).thenThrow(new IOException("disk"));
        when(resources.getResources(anyString())).thenThrow(new IOException("jar")).thenReturn(new Resource[]{broken});
        MarkdownRunbookSource source = new MarkdownRunbookSource(resources);

        assertThatThrownBy(source::load).isInstanceOf(UncheckedIOException.class).hasMessageContaining("jar");
        assertThatThrownBy(source::load).isInstanceOf(UncheckedIOException.class).hasMessageContaining("disk");
    }
}
