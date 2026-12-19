package io.breakmyprod.agent.application.shop;

import io.breakmyprod.agent.application.port.in.ObserveShopUseCase;
import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.domain.evidence.SystemHealth;
import java.util.Optional;

/** Keeps one reading for every visitor, so a slow or broken shop never holds their requests. */
public class ShopStatusService implements ObserveShopUseCase {

    private final Telemetry telemetry;
    private volatile SystemHealth reading;

    public ShopStatusService(Telemetry telemetry) {
        this.telemetry = telemetry;
    }

    @Override
    public void refresh() {
        try {
            reading = telemetry.health();
        } catch (RuntimeException unreachable) {
            reading = null;
        }
    }

    @Override
    public Optional<SystemHealth> latest() {
        return Optional.ofNullable(reading);
    }
}
