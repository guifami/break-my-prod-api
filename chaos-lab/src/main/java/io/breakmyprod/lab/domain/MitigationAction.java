package io.breakmyprod.lab.domain;

public enum MitigationAction {
    EVICT_CACHE,
    INTERRUPT_STUCK_WORKERS,
    RECYCLE_CONNECTION_POOL,
    CANCEL_PENDING_CALLS
}
