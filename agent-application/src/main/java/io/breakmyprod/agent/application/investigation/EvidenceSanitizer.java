package io.breakmyprod.agent.application.investigation;

import java.util.regex.Pattern;

/** Removes secrets and limits size before any text can reach a language model. */
public class EvidenceSanitizer {

    private static final Pattern KEY_VALUE_SECRET = Pattern.compile(
            "(?i)\\b(password|passwd|pwd|senha|secret|token|api[_-]?key)(\\s*[=:]\\s*)\\S+");
    private static final Pattern BEARER = Pattern.compile("(?i)\\bbearer\\s+\\S+");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");

    private final int maxLength;

    public EvidenceSanitizer(int maxLength) {
        this.maxLength = maxLength;
    }

    /** Keeps the end of the text, where the newest log lines are. */
    public String sanitize(String raw) {
        String bearerFree = BEARER.matcher(raw).replaceAll("Bearer [REDACTED]");
        String secretFree = KEY_VALUE_SECRET.matcher(bearerFree).replaceAll("$1$2[REDACTED]");
        String clean = EMAIL.matcher(secretFree).replaceAll("[EMAIL]");
        return clean.substring(Math.max(0, clean.length() - maxLength));
    }
}
