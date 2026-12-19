package io.breakmyprod.lab.application;

import io.breakmyprod.lab.application.port.in.BreakShopUseCase;
import io.breakmyprod.lab.application.port.out.Fault;
import io.breakmyprod.lab.application.port.out.LogReader;
import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class BreakShopService implements BreakShopUseCase {

    private final Map<FaultType, Fault> byType;
    private final Map<MitigationAction, Fault> byMitigation;
    private final LogReader logs;
    private final Duration maxFaultAge;
    private final Clock clock;
    private Instant brokenSince = Instant.MAX;

    public BreakShopService(List<Fault> faults, LogReader logs, Duration maxFaultAge, Clock clock) {
        this.byType = faults.stream().collect(Collectors.toMap(Fault::type, Function.identity()));
        this.byMitigation = faults.stream().collect(Collectors.toMap(Fault::mitigation, Function.identity()));
        this.logs = logs;
        this.maxFaultAge = maxFaultAge;
        this.clock = clock;
    }

    /** Starts from a clean shop, so symptoms of an older fault never mislead the agents. */
    @Override
    public synchronized void inject(FaultType type) {
        reset();
        brokenSince = clock.instant();
        byType.get(type).inject();
    }

    @Override
    public synchronized void mitigate(MitigationAction action) {
        byMitigation.get(action).mitigate();
    }

    @Override
    public synchronized void reset() {
        byType.values().forEach(Fault::mitigate);
        logs.clear();
        brokenSince = Instant.MAX;
    }

    @Override
    public synchronized boolean resetIfOverdue() {
        boolean overdue = brokenSince.isBefore(clock.instant().minus(maxFaultAge));
        if (overdue) {
            reset();
        }
        return overdue;
    }
}
