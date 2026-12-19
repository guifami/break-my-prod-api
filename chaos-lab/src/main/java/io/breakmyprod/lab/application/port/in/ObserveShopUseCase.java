package io.breakmyprod.lab.application.port.in;

import io.breakmyprod.lab.domain.ShopSource;
import io.breakmyprod.lab.domain.SystemHealth;
import java.util.List;

/** Read side of the lab. The only side exposed to language models. */
public interface ObserveShopUseCase {

    SystemHealth health();

    List<String> recentLogs();

    String threadDump();

    ShopSource source(String component);
}
