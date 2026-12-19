package io.breakmyprod.lab.application;

import java.util.Collection;

public class UnknownComponentException extends RuntimeException {

    public UnknownComponentException(String component, Collection<String> known) {
        super("Unknown component '%s'. Available: %s".formatted(component, String.join(", ", known)));
    }
}
