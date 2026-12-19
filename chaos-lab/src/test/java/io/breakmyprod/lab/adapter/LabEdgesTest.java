package io.breakmyprod.lab.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import io.breakmyprod.lab.ChaosLabApplication;
import io.breakmyprod.lab.adapter.in.schedule.LabWatchdog;
import io.breakmyprod.lab.adapter.out.logs.RecentLogs;
import io.breakmyprod.lab.adapter.out.source.ClasspathSourceCatalog;
import io.breakmyprod.lab.application.port.in.BreakShopUseCase;
import java.io.UncheckedIOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

class LabEdgesTest {

    @Test
    void keepsOnlyTheNewestLogLines() {
        RecentLogs logs = new RecentLogs(2);
        logs.start();
        for (String message : List.of("one", "two", "three")) {
            logs.doAppend(new LoggingEvent("", new LoggerContext().getLogger("shop.CartCache"), Level.WARN, message,
                    null, null));
        }

        assertThat(logs.recent()).hasSize(2).last().asString().startsWith("WARN [").endsWith("CartCache - three");
    }

    @Test
    void theWatchdogKeepsChecking() {
        BreakShopUseCase shop = mock(BreakShopUseCase.class);
        when(shop.resetIfOverdue()).thenReturn(true, false);
        LabWatchdog watchdog = new LabWatchdog(shop);

        watchdog.check();
        watchdog.check();

        verify(shop, times(2)).resetIfOverdue();
    }

    @Test
    void aListedComponentWithoutSourceIsAPackagingError() {
        ClasspathSourceCatalog catalog = new ClasspathSourceCatalog(List.of("Ghost"));

        assertThatThrownBy(() -> catalog.find("Ghost")).isInstanceOf(UncheckedIOException.class);
    }

    @Test
    void startsTheApplication() {
        String[] arguments = {"--x"};
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            ChaosLabApplication.main(arguments);

            spring.verify(() -> SpringApplication.run(ChaosLabApplication.class, arguments));
        }
    }
}
