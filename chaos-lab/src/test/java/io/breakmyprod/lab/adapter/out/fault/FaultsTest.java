package io.breakmyprod.lab.adapter.out.fault;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.zaxxer.hikari.HikariDataSource;
import io.breakmyprod.lab.shop.OrderStore;
import io.breakmyprod.lab.shop.PaymentDispatcher;
import io.breakmyprod.lab.shop.StockTransfer;
import java.sql.Connection;
import java.time.Duration;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import org.junit.jupiter.api.Test;

/** Timing and edge cases that the real faults only hit by chance. */
class FaultsTest {

    @Test
    void waitsUntilTheConditionIsMetOrTheLimitEnds() {
        Iterator<Boolean> answers = List.of(false, false, true).iterator();

        assertThat(Await.until(answers::next)).isTrue();
        assertThat(Await.until(() -> false, Duration.ofMillis(30))).isFalse();
    }

    @Test
    void transfersThatFinishLeaveTheShopHealthy() {
        DeadlockFault fault = new DeadlockFault(mock(StockTransfer.class));

        fault.inject();

        assertThat(fault.healthy()).isTrue();
    }

    @Test
    void waitsForEveryPaymentWorkerToBeBusyAndThenFree() {
        ThreadPoolExecutor workers = mock(ThreadPoolExecutor.class);
        when(workers.getMaximumPoolSize()).thenReturn(4);
        when(workers.getActiveCount()).thenReturn(2, 4, 4, 0);
        when(workers.getQueue()).thenReturn(new LinkedBlockingQueue<>());
        MissingTimeoutFault fault = new MissingTimeoutFault(new SimulatedGateway(), mock(PaymentDispatcher.class),
                workers);

        fault.inject();
        verify(workers, times(2)).getActiveCount();

        fault.mitigate();
        verify(workers, times(4)).getActiveCount();
        assertThat(fault.healthy()).isTrue();
    }

    @Test
    void theGatewayAnswersOnlyWhileItIsNotStalled() {
        SimulatedGateway gateway = new SimulatedGateway();
        assertThat(gateway.charge("1")).isCompletedWithValue("receipt-1");

        gateway.stall();
        assertThat(gateway.charge("2")).isNotDone();

        gateway.recover();
        assertThat(gateway.charge("3")).isCompletedWithValue("receipt-3");
    }

    @Test
    void acceptedOrdersDoNotLeak() throws Exception {
        HikariDataSource pool = mock(HikariDataSource.class);
        when(pool.getMaximumPoolSize()).thenReturn(1);
        OrderStore orders = mock(OrderStore.class);

        new ConnectionLeakFault(new RecyclableDataSource(() -> pool), orders).inject();

        verify(orders, times(3)).save(any(), any());
    }

    @Test
    void recyclingClosesTheOldPoolAndUsesANewOne() throws Exception {
        HikariDataSource first = mock(HikariDataSource.class);
        HikariDataSource second = mock(HikariDataSource.class);
        Connection connection = mock(Connection.class);
        when(second.getConnection()).thenReturn(connection);
        Iterator<HikariDataSource> pools = List.of(first, second).iterator();

        try (RecyclableDataSource dataSource = new RecyclableDataSource(pools::next)) {
            dataSource.recycle();

            verify(first).close();
            assertThat(dataSource.getConnection("ignored", "ignored")).isSameAs(connection);
        }
        verify(second).close();
    }
}
