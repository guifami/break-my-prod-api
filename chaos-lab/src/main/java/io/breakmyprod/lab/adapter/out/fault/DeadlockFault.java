package io.breakmyprod.lab.adapter.out.fault;

import io.breakmyprod.lab.application.port.out.Fault;
import io.breakmyprod.lab.application.port.out.HealthProbe;
import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;
import io.breakmyprod.lab.shop.StockTransfer;
import io.breakmyprod.lab.shop.Warehouse;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** Two transfers in opposite directions at the same moment: a real deadlock, seen by the JVM itself. */
public class DeadlockFault implements Fault, HealthProbe {

    private final StockTransfer transfers;
    private final Warehouse north = new Warehouse("warehouse-north", 100, Duration.ofMillis(200));
    private final Warehouse south = new Warehouse("warehouse-south", 100, Duration.ofMillis(200));
    private final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    private final List<Thread> workers = new CopyOnWriteArrayList<>();

    public DeadlockFault(StockTransfer transfers) {
        this.transfers = transfers;
    }

    @Override
    public FaultType type() {
        return FaultType.DEADLOCK;
    }

    @Override
    public MitigationAction mitigation() {
        return MitigationAction.INTERRUPT_STUCK_WORKERS;
    }

    @Override
    public void inject() {
        start("stock-worker-1", north, south);
        start("stock-worker-2", south, north);
        Await.until(() -> deadlocked() > 0 || finished());
    }

    @Override
    public void mitigate() {
        workers.forEach(Thread::interrupt);
        Await.until(this::finished);
        workers.clear();
    }

    @Override
    public boolean healthy() {
        return deadlocked() == 0;
    }

    @Override
    public Map<String, Double> metrics() {
        return Map.of(
                "jvm.threads.deadlocked", (double) deadlocked(),
                "stock.workers.alive", (double) workers.stream().filter(Thread::isAlive).count());
    }

    private boolean finished() {
        return workers.stream().noneMatch(Thread::isAlive);
    }

    private int deadlocked() {
        return Optional.ofNullable(threads.findDeadlockedThreads()).map(ids -> ids.length).orElse(0);
    }

    private void start(String name, Warehouse from, Warehouse to) {
        Thread worker = new Thread(() -> move(from, to), name);
        worker.setDaemon(true);
        workers.add(worker);
        worker.start();
    }

    private void move(Warehouse from, Warehouse to) {
        try {
            transfers.transfer(from, to, 1);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
