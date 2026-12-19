package io.breakmyprod.lab.shop;

import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Charges orders in the background using a small pool of workers. */
public class PaymentDispatcher {

    private static final Logger LOG = LoggerFactory.getLogger(PaymentDispatcher.class);

    private final PaymentGateway gateway;
    private final ThreadPoolExecutor workers;

    public PaymentDispatcher(PaymentGateway gateway, ThreadPoolExecutor workers) {
        this.gateway = gateway;
        this.workers = workers;
    }

    public Future<String> pay(String orderId) {
        LOG.info("Payment {} requested, {} workers busy and {} payments queued",
                orderId, workers.getActiveCount(), workers.getQueue().size());
        return workers.submit(() -> charge(orderId));
    }

    private String charge(String orderId) throws Exception {
        LOG.info("Waiting for the gateway to charge {}", orderId);
        String receipt = gateway.charge(orderId).get();
        LOG.info("Payment {} confirmed with receipt {}", orderId, receipt);
        return receipt;
    }
}
