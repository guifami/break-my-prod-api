package io.breakmyprod.agent.application.port.in;

import io.breakmyprod.agent.domain.evidence.SystemHealth;
import java.util.Optional;

public interface ObserveShopUseCase {

    /** Takes a new reading of the shop. */
    void refresh();

    /** The latest reading. Empty while the shop cannot be reached. */
    Optional<SystemHealth> latest();
}
