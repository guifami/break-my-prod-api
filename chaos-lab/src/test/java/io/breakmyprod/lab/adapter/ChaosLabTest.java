package io.breakmyprod.lab.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.breakmyprod.lab.adapter.in.mcp.ShopTelemetryTools;
import io.breakmyprod.lab.application.UnknownComponentException;
import io.breakmyprod.lab.domain.FaultType;
import io.breakmyprod.lab.domain.MitigationAction;
import io.breakmyprod.lab.shop.StockTransfer;
import io.breakmyprod.lab.shop.Warehouse;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Real faults in a real context: nothing is mocked here. */
@SpringBootTest(properties = "lab.token=secret")
@AutoConfigureMockMvc
class ChaosLabTest {

    @Autowired
    private MockMvc http;

    @Autowired
    private ShopTelemetryTools tools;

    @AfterEach
    void repair() throws Exception {
        call("/internal/reset");
        assertThat(tools.health().healthy()).isTrue();
        assertThat(tools.recentLogs()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        "MEMORY_LEAK,     EVICT_CACHE,             cart.cache.entries,       CartCache holds 3000 sessions",
        "DEADLOCK,        INTERRUPT_STUCK_WORKERS, jvm.threads.deadlocked,   now waiting for warehouse-north",
        "CONNECTION_LEAK, RECYCLE_CONNECTION_POOL, db.pool.active,           Connection is not available",
        "MISSING_TIMEOUT, CANCEL_PENDING_CALLS,    payments.queue.size,      Waiting for the gateway to charge"
    })
    void eachFaultShowsItsSymptomsUntilItsOwnMitigation(FaultType fault, MitigationAction mitigation, String metric,
                                                        String log) throws Exception {
        double before = tools.health().metrics().get(metric);

        call("/internal/faults/" + fault);

        assertThat(tools.health().healthy()).isFalse();
        assertThat(tools.health().metrics().get(metric)).isGreaterThan(before);
        assertThat(tools.recentLogs()).contains(log);

        call("/internal/mitigations/" + mitigation);

        assertThat(tools.health().healthy()).isTrue();
    }

    @Test
    void theWrongMitigationDoesNotHeal() throws Exception {
        call("/internal/faults/DEADLOCK");
        call("/internal/mitigations/EVICT_CACHE");

        assertThat(tools.health().healthy()).isFalse();
    }

    @Test
    void theThreadDumpNamesTheLocksAndTheShopCode() throws Exception {
        assertThat(tools.threadDump()).isEqualTo("No thread is running shop code.");

        call("/internal/faults/DEADLOCK");

        assertThat(tools.threadDump()).contains("\"stock-worker-1\" WAITING", "held by stock-worker-2",
                "io.breakmyprod.lab.shop.StockTransfer.transfer");
    }

    @Test
    void aThreadMayWaitWithoutALockOwner() throws Exception {
        call("/internal/faults/MISSING_TIMEOUT");

        assertThat(tools.threadDump()).contains("payment-worker-", "waiting for").doesNotContain("held by");
    }

    @Test
    void aBusyThreadMayWaitForNoLockAtAll() throws Exception {
        Warehouse slow = new Warehouse("slow", 1, Duration.ofMinutes(1));
        Thread scanning = new Thread(() -> transfer(slow), "scanning");
        scanning.start();

        await().until(() -> tools.threadDump().contains("\"scanning\" TIMED_WAITING"));
        assertThat(tools.threadDump()).doesNotContain("waiting for");

        scanning.interrupt();
        scanning.join();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CartCache", "StockTransfer", "OrderStore", "PaymentDispatcher"})
    void servesTheRealSourceCode(String component) {
        assertThat(tools.source(component).content()).contains("public class " + component);
        assertThat(tools.source(component).path()).endsWith("/shop/" + component + ".java");
    }

    @Test
    void refusesToReadAnythingElse() {
        assertThatThrownBy(() -> tools.source("../../application"))
                .isInstanceOf(UnknownComponentException.class)
                .hasMessageContaining("CartCache");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "wrong"})
    void nobodyBreaksTheShopWithoutTheToken(String token) throws Exception {
        http.perform(post("/internal/faults/DEADLOCK").header("X-Lab-Token", token))
                .andExpect(status().isUnauthorized());
        http.perform(post("/internal/faults/DEADLOCK")).andExpect(status().isUnauthorized());
    }

    private static void transfer(Warehouse from) {
        try {
            new StockTransfer().transfer(from, new Warehouse("other", 0, Duration.ZERO), 1);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void call(String path) throws Exception {
        http.perform(post(path).header("X-Lab-Token", "secret")).andExpect(status().isNoContent());
    }
}
