package io.breakmyprod.lab.application;

import io.breakmyprod.lab.application.port.in.ObserveShopUseCase;
import io.breakmyprod.lab.application.port.out.HealthProbe;
import io.breakmyprod.lab.application.port.out.LogReader;
import io.breakmyprod.lab.application.port.out.SourceCatalog;
import io.breakmyprod.lab.application.port.out.ThreadInspector;
import io.breakmyprod.lab.domain.ShopSource;
import io.breakmyprod.lab.domain.SystemHealth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ObserveShopService implements ObserveShopUseCase {

    private final List<HealthProbe> probes;
    private final LogReader logs;
    private final ThreadInspector threads;
    private final SourceCatalog sources;

    public ObserveShopService(List<HealthProbe> probes, LogReader logs, ThreadInspector threads,
                              SourceCatalog sources) {
        this.probes = List.copyOf(probes);
        this.logs = logs;
        this.threads = threads;
        this.sources = sources;
    }

    @Override
    public SystemHealth health() {
        Map<String, Double> metrics = new HashMap<>();
        probes.forEach(probe -> metrics.putAll(probe.metrics()));
        return new SystemHealth(probes.stream().allMatch(HealthProbe::healthy), metrics);
    }

    @Override
    public List<String> recentLogs() {
        return logs.recent();
    }

    @Override
    public String threadDump() {
        return threads.dump();
    }

    @Override
    public ShopSource source(String component) {
        return sources.find(component);
    }
}
