package io.breakmyprod.agent.domain.incident;

public class IllegalTransitionException extends RuntimeException {

    public IllegalTransitionException(IncidentStatus from, IncidentStatus to) {
        super("Incident cannot move from %s to %s".formatted(from, to));
    }
}
