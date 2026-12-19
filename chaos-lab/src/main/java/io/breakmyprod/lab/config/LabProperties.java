package io.breakmyprod.lab.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param token            shared secret of the internal API
 * @param maxFaultAge      how long a fault may stay active before the watchdog resets the shop
 * @param watchdogInterval how often the watchdog looks
 */
@ConfigurationProperties("lab")
public record LabProperties(String token, Duration maxFaultAge, Duration watchdogInterval) {
}
