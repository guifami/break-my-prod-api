package io.breakmyprod.agent.domain.incident;

/**
 * What the visitor broke. It is the ground truth used to score the agents and must never reach them.
 */
public enum Scenario {

    MEMORY_LEAK(RootCause.MEMORY_LEAK),
    DEADLOCK(RootCause.DEADLOCK),
    CONNECTION_LEAK(RootCause.CONNECTION_LEAK),
    MISSING_TIMEOUT(RootCause.MISSING_TIMEOUT);

    private final RootCause expectedCause;

    Scenario(RootCause expectedCause) {
        this.expectedCause = expectedCause;
    }

    public RootCause expectedCause() {
        return expectedCause;
    }
}
