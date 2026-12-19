package io.breakmyprod.agent.infrastructure.adapter.in.lifecycle;

import io.breakmyprod.agent.application.port.in.LoadKnowledgeUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class KnowledgeLoader implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(KnowledgeLoader.class);

    private final LoadKnowledgeUseCase knowledge;

    public KnowledgeLoader(LoadKnowledgeUseCase knowledge) {
        this.knowledge = knowledge;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        LOG.info("Indexed {} knowledge documents", knowledge.load());
    }
}
