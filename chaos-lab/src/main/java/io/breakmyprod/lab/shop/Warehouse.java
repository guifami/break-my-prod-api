package io.breakmyprod.lab.shop;

import java.time.Duration;
import java.util.concurrent.locks.ReentrantLock;

/** A warehouse whose stock is counted by a slow physical scanner. */
public class Warehouse {

    private final String name;
    private final Duration scanTime;
    private final ReentrantLock lock = new ReentrantLock();
    private int stock;

    public Warehouse(String name, int stock, Duration scanTime) {
        this.name = name;
        this.stock = stock;
        this.scanTime = scanTime;
    }

    public String name() {
        return name;
    }

    ReentrantLock lock() {
        return lock;
    }

    int scan() throws InterruptedException {
        Thread.sleep(scanTime.toMillis());
        return stock;
    }

    void add(int quantity) {
        stock += quantity;
    }

    public int stock() {
        return stock;
    }
}
