package io.breakmyprod.agent.domain.patch;

import java.util.Objects;
import java.util.Optional;

/** New content for exactly one existing file. The path always comes from the original, never from a model. */
public record PatchProposal(SourceFile original, String patchedContent, String explanation) {

    private static final int MAX_LENGTH = 20_000;

    public PatchProposal {
        Objects.requireNonNull(original, "original");
        Objects.requireNonNull(patchedContent, "patchedContent");
        Objects.requireNonNull(explanation, "explanation");
    }

    /** Accepts a draft only when it changes the file, keeps its class and package, and has a sane size. */
    public static Optional<PatchProposal> from(SourceFile original, String draft, String explanation) {
        String patched = draft.strip() + "\n";
        boolean acceptable = patched.length() <= MAX_LENGTH
                && !patched.strip().equals(original.content().strip())
                && patched.contains("class " + original.component())
                && patched.contains(packageLine(original.content()));
        return Optional.of(new PatchProposal(original, patched, explanation)).filter(proposal -> acceptable);
    }

    private static String packageLine(String source) {
        return source.lines().filter(line -> line.startsWith("package ")).findFirst().orElse("package ");
    }
}
