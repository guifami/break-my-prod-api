package io.breakmyprod.lab.domain;

import java.util.Map;

public record SystemHealth(boolean healthy, Map<String, Double> metrics) {

    public SystemHealth {
        metrics = Map.copyOf(metrics);
    }
}
