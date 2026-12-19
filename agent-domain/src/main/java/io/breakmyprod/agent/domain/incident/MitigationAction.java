package io.breakmyprod.agent.domain.incident;

/** Closed list of actions that can touch the running system. */
public enum MitigationAction {

    EVICT_CACHE("Esvaziar o cache de carrinhos"),
    INTERRUPT_STUCK_WORKERS("Interromper as threads travadas"),
    RECYCLE_CONNECTION_POOL("Reciclar o pool de conexões"),
    CANCEL_PENDING_CALLS("Cancelar as chamadas pendentes ao gateway"),
    NONE("Nenhuma ação segura disponível");

    private final String description;

    MitigationAction(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
