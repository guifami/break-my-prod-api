package io.breakmyprod.lab.adapter.out.source;

import io.breakmyprod.lab.application.UnknownComponentException;
import io.breakmyprod.lab.application.port.out.SourceCatalog;
import io.breakmyprod.lab.domain.ShopSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ClassPathResource;

/** Serves the source of the shop, packed in the jar by the build. Only listed components can be read. */
public class ClasspathSourceCatalog implements SourceCatalog {

    private static final String PACKAGE_PATH = "io/breakmyprod/lab/shop/";

    private final List<String> components;

    public ClasspathSourceCatalog(List<String> components) {
        this.components = List.copyOf(components);
    }

    @Override
    public ShopSource find(String component) {
        if (!components.contains(component)) {
            throw new UnknownComponentException(component, components);
        }
        String file = PACKAGE_PATH + component + ".java";
        try {
            String content = new ClassPathResource("shop-sources/" + file).getContentAsString(StandardCharsets.UTF_8);
            return new ShopSource(component, "chaos-lab/src/main/java/" + file, content);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
