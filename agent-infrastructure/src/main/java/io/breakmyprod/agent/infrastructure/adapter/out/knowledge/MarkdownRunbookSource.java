package io.breakmyprod.agent.infrastructure.adapter.out.knowledge;

import io.breakmyprod.agent.application.port.out.RunbookSource;
import io.breakmyprod.agent.domain.knowledge.KnowledgeDocument;
import io.breakmyprod.agent.domain.knowledge.KnowledgeKind;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

/** Loads {@code runbooks/*.md}. The first line of each file is its title. */
@Component
public class MarkdownRunbookSource implements RunbookSource {

    private static final String LOCATION = "classpath:runbooks/*.md";

    private final ResourcePatternResolver resources;

    public MarkdownRunbookSource(ResourcePatternResolver resources) {
        this.resources = resources;
    }

    @Override
    public List<KnowledgeDocument> load() {
        try {
            return Arrays.stream(resources.getResources(LOCATION)).map(MarkdownRunbookSource::read).toList();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static KnowledgeDocument read(Resource file) {
        try {
            String text = file.getContentAsString(StandardCharsets.UTF_8).strip();
            String title = text.lines().findFirst().orElseThrow().replaceFirst("^#\\s*", "");
            String name = file.getFilename().replace(".md", "");
            return new KnowledgeDocument("runbook:" + name, KnowledgeKind.RUNBOOK, title, text);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
