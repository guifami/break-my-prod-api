package io.breakmyprod.agent.application.port.in;

public interface LoadKnowledgeUseCase {

    /** Indexes runbooks and past postmortems. Safe to repeat. Returns how many documents were indexed. */
    int load();
}
