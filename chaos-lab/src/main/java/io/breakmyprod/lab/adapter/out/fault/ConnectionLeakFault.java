package io.breakmyprod.lab.adapter.out.fault;

import io.breakmyprod.lab.application.port.out.Fault;
import io.breakmyprod.lab.application.port.out.HealthProbe;
import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;
import io.breakmyprod.lab.shop.OrderStore;
import java.sql.SQLException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Orders without a customer. The database rejects them and each rejection costs one connection. */
public class ConnectionLeakFault implements Fault, HealthProbe {

    private static final Logger LOG = LoggerFactory.getLogger(ConnectionLeakFault.class);
    private static final int EXTRA_ORDERS = 2;

    private final RecyclableDataSource dataSource;
    private final OrderStore orders;

    public ConnectionLeakFault(RecyclableDataSource dataSource, OrderStore orders) {
        this.dataSource = dataSource;
        this.orders = orders;
    }

    @Override
    public FaultType type() {
        return FaultType.CONNECTION_LEAK;
    }

    @Override
    public MitigationAction mitigation() {
        return MitigationAction.RECYCLE_CONNECTION_POOL;
    }

    @Override
    public void inject() {
        for (int order = 0; order < dataSource.capacity() + EXTRA_ORDERS; order++) {
            placeInvalidOrder("order-" + order);
        }
    }

    @Override
    public void mitigate() {
        if (!healthy()) {
            dataSource.recycle();
        }
    }

    @Override
    public boolean healthy() {
        return dataSource.pool().getActiveConnections() < dataSource.capacity();
    }

    @Override
    public Map<String, Double> metrics() {
        return Map.of(
                "db.pool.active", (double) dataSource.pool().getActiveConnections(),
                "db.pool.idle", (double) dataSource.pool().getIdleConnections(),
                "db.pool.max", (double) dataSource.capacity());
    }

    /** The failure is the point: the shop has already logged it. */
    private void placeInvalidOrder(String id) {
        try {
            orders.save(id, null);
        } catch (SQLException expected) {
            LOG.debug("Rejected {}", id, expected);
        }
    }
}
