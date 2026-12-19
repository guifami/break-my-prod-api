package io.breakmyprod.lab.adapter.out.fault;

import io.breakmyprod.lab.application.port.out.Fault;
import io.breakmyprod.lab.application.port.out.HealthProbe;
import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;
import io.breakmyprod.lab.shop.PaymentDispatcher;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;

/** The payment company stops answering while orders keep arriving. */
public class MissingTimeoutFault implements Fault, HealthProbe {

    private static final int PAYMENTS = 12;

    private final SimulatedGateway gateway;
    private final PaymentDispatcher dispatcher;
    private final ThreadPoolExecutor workers;
    private final List<Future<String>> payments = new CopyOnWriteArrayList<>();

    public MissingTimeoutFault(SimulatedGateway gateway, PaymentDispatcher dispatcher, ThreadPoolExecutor workers) {
        this.gateway = gateway;
        this.dispatcher = dispatcher;
        this.workers = workers;
    }

    @Override
    public FaultType type() {
        return FaultType.MISSING_TIMEOUT;
    }

    @Override
    public MitigationAction mitigation() {
        return MitigationAction.CANCEL_PENDING_CALLS;
    }

    @Override
    public void inject() {
        gateway.stall();
        for (int order = 0; order < PAYMENTS; order++) {
            payments.add(dispatcher.pay("order-" + order));
        }
        Await.until(() -> workers.getActiveCount() == workers.getMaximumPoolSize());
    }

    @Override
    public void mitigate() {
        gateway.recover();
        payments.forEach(payment -> payment.cancel(true));
        payments.clear();
        workers.purge();
        Await.until(() -> workers.getActiveCount() == 0);
    }

    @Override
    public boolean healthy() {
        return workers.getQueue().isEmpty();
    }

    @Override
    public Map<String, Double> metrics() {
        return Map.of(
                "payments.workers.active", (double) workers.getActiveCount(),
                "payments.workers.max", (double) workers.getMaximumPoolSize(),
                "payments.queue.size", (double) workers.getQueue().size());
    }
}
