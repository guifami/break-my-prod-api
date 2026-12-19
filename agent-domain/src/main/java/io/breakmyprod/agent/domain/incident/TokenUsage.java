package io.breakmyprod.agent.domain.incident;

/** Tokens spent by the language models. Zero when the deterministic rules did the work. */
public record TokenUsage(long prompt, long completion) {

    public static final TokenUsage NONE = new TokenUsage(0, 0);

    public TokenUsage {
        if (prompt < 0 || completion < 0) {
            throw new IllegalArgumentException("Token counts cannot be negative");
        }
    }

    public TokenUsage plus(TokenUsage other) {
        return new TokenUsage(prompt + other.prompt, completion + other.completion);
    }

    public long total() {
        return prompt + completion;
    }
}
