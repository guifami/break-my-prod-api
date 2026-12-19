package io.breakmyprod.lab.adapter.in.schedule;

import io.breakmyprod.lab.application.port.in.BreakShopUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Last line of defence: repairs the shop even if the agent service dies in the middle of an incident. */
@Component
public class LabWatchdog {

    private static final Logger LOG = LoggerFactory.getLogger(LabWatchdog.class);

    private final BreakShopUseCase shop;

    public LabWatchdog(BreakShopUseCase shop) {
        this.shop = shop;
    }

    @Scheduled(fixedDelayString = "${lab.watchdog-interval}")
    public void check() {
        if (shop.resetIfOverdue()) {
            LOG.warn("A fault was active for too long, the shop was reset");
        }
    }
}
