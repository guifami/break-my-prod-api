package io.breakmyprod.lab.application.port.in;

import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;

/** Write side of the lab. Reachable only through the internal, token-protected API. */
public interface BreakShopUseCase {

    void inject(FaultType type);

    void mitigate(MitigationAction action);

    void reset();

    /** Resets the shop if a fault has been active for too long. Returns true when it did. */
    boolean resetIfOverdue();
}
