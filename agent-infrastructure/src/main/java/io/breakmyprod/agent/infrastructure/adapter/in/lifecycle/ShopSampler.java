package io.breakmyprod.agent.infrastructure.adapter.in.lifecycle;

import io.breakmyprod.agent.application.port.in.ObserveShopUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ShopSampler {

    private final ObserveShopUseCase shop;

    public ShopSampler(ObserveShopUseCase shop) {
        this.shop = shop;
    }

    @Scheduled(fixedDelayString = "${agent.lab.sample-interval}")
    public void sample() {
        shop.refresh();
    }
}
