package io.breakmyprod.lab.shop;

import java.util.concurrent.CompletableFuture;

/** The external company that charges the card. */
public interface PaymentGateway {

    CompletableFuture<String> charge(String orderId);
}
