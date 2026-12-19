package io.breakmyprod.agent.domain.evidence;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public record SystemHealth(boolean healthy, Map<String, Double> metrics) {

    public SystemHealth {
        metrics = Map.copyOf(metrics);
    }

    public String describe() {
        return new TreeMap<>(metrics).entrySet().stream()
                .map(metric -> metric.getKey() + "=" + metric.getValue())
                .collect(Collectors.joining(System.lineSeparator()));
    }
}
