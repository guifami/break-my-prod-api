package io.breakmyprod.agent.domain.incident;

/**
 * Everything an agent may conclude. Each cause carries the only mitigation allowed for it, so a
 * language model chooses a cause and never a command to run.
 */
public enum RootCause {

    MEMORY_LEAK("Vazamento de memória", MitigationAction.EVICT_CACHE),
    DEADLOCK("Deadlock entre threads", MitigationAction.INTERRUPT_STUCK_WORKERS),
    CONNECTION_LEAK("Vazamento de conexões do banco", MitigationAction.RECYCLE_CONNECTION_POOL),
    MISSING_TIMEOUT("Chamada externa sem timeout", MitigationAction.CANCEL_PENDING_CALLS),
    UNKNOWN("Causa não identificada", MitigationAction.NONE);

    private final String title;
    private final MitigationAction mitigation;

    RootCause(String title, MitigationAction mitigation) {
        this.title = title;
        this.mitigation = mitigation;
    }

    public String title() {
        return title;
    }

    public MitigationAction mitigation() {
        return mitigation;
    }

    public boolean identified() {
        return this != UNKNOWN;
    }
}
