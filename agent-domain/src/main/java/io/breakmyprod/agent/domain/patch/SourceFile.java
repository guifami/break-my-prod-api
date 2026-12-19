package io.breakmyprod.agent.domain.patch;

import java.util.Objects;

public record SourceFile(String component, String path, String content) {

    public SourceFile {
        Objects.requireNonNull(component, "component");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(content, "content");
    }

    public String fileName() {
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
