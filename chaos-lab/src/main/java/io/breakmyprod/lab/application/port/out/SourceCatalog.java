package io.breakmyprod.lab.application.port.out;

import io.breakmyprod.lab.domain.ShopSource;

public interface SourceCatalog {

    ShopSource find(String component);
}
