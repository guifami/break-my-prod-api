package io.breakmyprod.agent.domain.incident;

import java.util.Set;

public enum IncidentStatus {

    INVESTIGATING,
    AWAITING_APPROVAL,
    REMEDIATING,
    RESOLVED,
    REJECTED,
    FAILED,
    EXPIRED;

    public static Set<IncidentStatus> activeStatuses() {
        return Set.of(INVESTIGATING, AWAITING_APPROVAL, REMEDIATING);
    }

    public boolean active() {
        return activeStatuses().contains(this);
    }

    public boolean canMoveTo(IncidentStatus next) {
        return switch (this) {
            case INVESTIGATING -> Set.of(AWAITING_APPROVAL, FAILED, EXPIRED).contains(next);
            case AWAITING_APPROVAL -> Set.of(REMEDIATING, REJECTED, EXPIRED).contains(next);
            case REMEDIATING -> Set.of(RESOLVED, FAILED, EXPIRED).contains(next);
            case RESOLVED, REJECTED, FAILED, EXPIRED -> false;
        };
    }
}
