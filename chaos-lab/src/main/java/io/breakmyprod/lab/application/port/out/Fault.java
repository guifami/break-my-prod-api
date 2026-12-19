package io.breakmyprod.lab.application.port.out;

import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;

/** A way of breaking the shop and of bringing it back. New faults are new implementations, nothing else changes. */
public interface Fault {

    FaultType type();

    MitigationAction mitigation();

    /** Puts real load on the shop and returns once the symptoms are visible. */
    void inject();

    void mitigate();
}
