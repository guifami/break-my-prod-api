package io.breakmyprod.lab.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.breakmyprod.lab.application.port.out.Fault;
import io.breakmyprod.lab.application.port.out.HealthProbe;
import io.breakmyprod.lab.application.port.out.LogReader;
import io.breakmyprod.lab.application.port.out.SourceCatalog;
import io.breakmyprod.lab.application.port.out.ThreadInspector;
import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;
import io.breakmyprod.lab.domain.ShopSource;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class LabServicesTest {

    private final Fault deadlock = fault(FaultType.DEADLOCK, MitigationAction.INTERRUPT_STUCK_WORKERS);
    private final Fault leak = fault(FaultType.MEMORY_LEAK, MitigationAction.EVICT_CACHE);
    private final LogReader logs = mock(LogReader.class);
    private final Clock clock = mock(Clock.class);
    private final BreakShopService breaking =
            new BreakShopService(List.of(deadlock, leak), logs, Duration.ofMinutes(15), clock);

    @BeforeEach
    void startClock() {
        when(clock.instant()).thenReturn(Instant.EPOCH);
        clearInvocations(deadlock, leak);
    }

    @Test
    void everyFaultStartsFromACleanShop() {
        breaking.inject(FaultType.DEADLOCK);

        InOrder steps = inOrder(deadlock, leak, logs);
        steps.verify(leak).mitigate();
        steps.verify(logs).clear();
        steps.verify(deadlock).inject();
    }

    @Test
    void aMitigationReachesOnlyItsFault() {
        breaking.mitigate(MitigationAction.EVICT_CACHE);

        verify(leak).mitigate();
        verifyNoInteractions(deadlock);
    }

    @Test
    void theWatchdogResetsOnlyOverdueFaults() {
        assertThat(breaking.resetIfOverdue()).isFalse();

        breaking.inject(FaultType.DEADLOCK);
        when(clock.instant()).thenReturn(Instant.EPOCH.plus(Duration.ofMinutes(14)));
        assertThat(breaking.resetIfOverdue()).isFalse();

        when(clock.instant()).thenReturn(Instant.EPOCH.plus(Duration.ofMinutes(16)));
        assertThat(breaking.resetIfOverdue()).isTrue();
        assertThat(breaking.resetIfOverdue()).isFalse();
    }

    @Test
    void oneSickPartMakesTheShopUnhealthy() {
        ThreadInspector threads = mock(ThreadInspector.class);
        SourceCatalog sources = mock(SourceCatalog.class);
        ShopSource source = new ShopSource("CartCache", "path", "content");
        when(threads.dump()).thenReturn("dump");
        when(logs.recent()).thenReturn(List.of("line"));
        when(sources.find("CartCache")).thenReturn(source);
        ObserveShopService observing = new ObserveShopService(
                List.of(probe(true, "a", 1), probe(false, "b", 2)), logs, threads, sources);

        assertThat(observing.health().healthy()).isFalse();
        assertThat(observing.health().metrics()).isEqualTo(Map.of("a", 1.0, "b", 2.0));
        assertThat(observing.recentLogs()).containsExactly("line");
        assertThat(observing.threadDump()).isEqualTo("dump");
        assertThat(observing.source("CartCache")).isEqualTo(source);
    }

    private static HealthProbe probe(boolean healthy, String metric, double value) {
        HealthProbe probe = mock(HealthProbe.class);
        when(probe.healthy()).thenReturn(healthy);
        when(probe.metrics()).thenReturn(Map.of(metric, value));
        return probe;
    }

    private static Fault fault(FaultType type, MitigationAction mitigation) {
        Fault fault = mock(Fault.class);
        when(fault.type()).thenReturn(type);
        when(fault.mitigation()).thenReturn(mitigation);
        return fault;
    }
}
