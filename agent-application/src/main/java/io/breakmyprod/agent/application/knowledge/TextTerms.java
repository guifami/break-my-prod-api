package io.breakmyprod.agent.application.knowledge;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Splits text into comparable terms: lower case, without accents and without very short words. */
public final class TextTerms {

    private static final int MIN_LENGTH = 3;

    private TextTerms() {
    }

    public static List<String> of(String text) {
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return Arrays.stream(plain.split("[^a-z0-9]+")).filter(term -> term.length() >= MIN_LENGTH).toList();
    }
}
