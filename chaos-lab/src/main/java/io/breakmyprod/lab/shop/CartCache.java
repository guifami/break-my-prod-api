package io.breakmyprod.lab.shop;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Keeps the cart of each visitor session in memory. */
public class CartCache {

    private static final Logger LOG = LoggerFactory.getLogger(CartCache.class);
    private static final int REPORT_EVERY = 1_000;

    private final Map<String, byte[]> cartsBySession = new ConcurrentHashMap<>();

    public void remember(String sessionId, byte[] cart) {
        cartsBySession.put(sessionId, cart);
        if (cartsBySession.size() % REPORT_EVERY == 0) {
            LOG.warn("CartCache holds {} sessions and {} KB, 0 sessions removed since startup",
                    entries(), retainedBytes() / 1024);
        }
    }

    public int entries() {
        return cartsBySession.size();
    }

    public long retainedBytes() {
        return cartsBySession.values().stream().mapToLong(cart -> cart.length).sum();
    }

    public void clear() {
        cartsBySession.clear();
    }
}
