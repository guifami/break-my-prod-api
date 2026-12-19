package io.breakmyprod.agent.infrastructure.adapter.in.rest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Protects actions that leave the sandbox. Without a configured token nobody passes. */
public class OwnerGate {

    static final String HEADER = "X-Owner-Token";

    private final String expected;

    public OwnerGate(String expected) {
        this.expected = expected;
    }

    public void check(String received) {
        boolean allowed = !expected.isBlank() && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), received.getBytes(StandardCharsets.UTF_8));
        if (!allowed) {
            throw new OwnerOnlyException();
        }
    }
}
