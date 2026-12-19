package io.breakmyprod.lab.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** The shop works on a normal day. Its defects only show under the load the faults create. */
class ShopTest {

    private static final String DATABASE = "jdbc:h2:mem:shop-test;DB_CLOSE_DELAY=-1";

    @Test
    void transfersStock() throws Exception {
        Warehouse north = new Warehouse("north", 10, Duration.ZERO);
        Warehouse south = new Warehouse("south", 0, Duration.ZERO);

        new StockTransfer().transfer(north, south, 4);

        assertThat(north.stock()).isEqualTo(6);
        assertThat(south.stock()).isEqualTo(4);
    }

    @Test
    void savesAnOrder() throws Exception {
        try (Connection connection = DriverManager.getConnection(DATABASE)) {
            connection.createStatement().execute("CREATE TABLE orders (id VARCHAR(60), customer VARCHAR(60))");

            new OrderStore(new DriverManagerDataSource(DATABASE)).save("order-1", "Ana");

            ResultSet saved = connection.createStatement().executeQuery("SELECT customer FROM orders");
            assertThat(saved.next()).isTrue();
            assertThat(saved.getString(1)).isEqualTo("Ana");
        }
    }

    @Test
    void confirmsAPayment() throws Exception {
        ThreadPoolExecutor workers = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
        try {
            PaymentGateway gateway = order -> CompletableFuture.completedFuture("receipt-" + order);

            assertThat(new PaymentDispatcher(gateway, workers).pay("1").get(5, TimeUnit.SECONDS))
                    .isEqualTo("receipt-1");
        } finally {
            workers.shutdownNow();
        }
    }
}
