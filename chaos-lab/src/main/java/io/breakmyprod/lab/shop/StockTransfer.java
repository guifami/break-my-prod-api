package io.breakmyprod.lab.shop;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Moves stock from one warehouse to another. */
public class StockTransfer {

    private static final Logger LOG = LoggerFactory.getLogger(StockTransfer.class);

    public void transfer(Warehouse from, Warehouse to, int quantity) throws InterruptedException {
        LOG.info("Moving {} items from {} to {}", quantity, from.name(), to.name());
        from.lock().lockInterruptibly();
        try {
            int available = from.scan();
            LOG.info("{} locked with {} items, now waiting for {}", from.name(), available, to.name());
            to.lock().lockInterruptibly();
            try {
                from.add(-quantity);
                to.add(quantity);
                LOG.info("Moved {} items from {} to {}", quantity, from.name(), to.name());
            } finally {
                to.lock().unlock();
            }
        } finally {
            from.lock().unlock();
        }
    }
}
