package io.breakmyprod.lab.application.port.out;

import java.util.Map;

public interface HealthProbe {

    boolean healthy();

    Map<String, Double> metrics();
}
