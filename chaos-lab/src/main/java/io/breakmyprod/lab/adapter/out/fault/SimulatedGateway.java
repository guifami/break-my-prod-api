package io.breakmyprod.lab.adapter.out.fault;

import io.breakmyprod.lab.shop.PaymentGateway;
import java.util.concurrent.CompletableFuture;

/** Stands in for the payment company. While stalled it accepts the call and never answers. */
public class SimulatedGateway implements PaymentGateway {

    private volatile boolean stalled;

    @Override
    public CompletableFuture<String> charge(String orderId) {
        return stalled ? new CompletableFuture<>() : CompletableFuture.completedFuture("receipt-" + orderId);
    }

    void stall() {
        stalled = true;
    }

    void recover() {
        stalled = false;
    }
}
