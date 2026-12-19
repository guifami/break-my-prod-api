package io.breakmyprod.agent.infrastructure.adapter.view;

import io.breakmyprod.agent.domain.evidence.SystemHealth;
import java.util.Map;

public record ShopView(boolean healthy, Map<String, Double> metrics) {

    public static ShopView of(SystemHealth health) {
        return new ShopView(health.healthy(), health.metrics());
    }
}
