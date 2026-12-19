package io.breakmyprod.lab.adapter.out.fault;

import io.breakmyprod.lab.application.port.out.Fault;
import io.breakmyprod.lab.application.port.out.HealthProbe;
import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;
import io.breakmyprod.lab.shop.CartCache;
import java.util.Map;

/** A burst of visitors that never come back. The size is fixed, so the JVM survives the leak. */
public class MemoryLeakFault implements Fault, HealthProbe {

    private static final int SESSIONS = 3_000;
    private static final int CART_BYTES = 10 * 1024;
    private static final int HEALTHY_LIMIT = 1_000;

    private final CartCache cache;

    public MemoryLeakFault(CartCache cache) {
        this.cache = cache;
    }

    @Override
    public FaultType type() {
        return FaultType.MEMORY_LEAK;
    }

    @Override
    public MitigationAction mitigation() {
        return MitigationAction.EVICT_CACHE;
    }

    @Override
    public void inject() {
        for (int visitor = 0; visitor < SESSIONS; visitor++) {
            cache.remember("session-" + visitor, new byte[CART_BYTES]);
        }
    }

    @Override
    public void mitigate() {
        cache.clear();
    }

    @Override
    public boolean healthy() {
        return cache.entries() <= HEALTHY_LIMIT;
    }

    @Override
    public Map<String, Double> metrics() {
        return Map.of(
                "cart.cache.entries", (double) cache.entries(),
                "cart.cache.retained.kb", cache.retainedBytes() / 1024.0);
    }
}
