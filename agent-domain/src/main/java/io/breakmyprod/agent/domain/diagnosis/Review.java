package io.breakmyprod.agent.domain.diagnosis;

import java.util.Objects;

/** Verdict of the agent that tries to refute a diagnosis. */
public record Review(boolean approved, String critique) {

    public Review {
        Objects.requireNonNull(critique, "critique");
    }

    public static Review approve(String critique) {
        return new Review(true, critique);
    }

    public static Review refute(String critique) {
        return new Review(false, critique);
    }
}
