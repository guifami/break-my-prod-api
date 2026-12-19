package io.breakmyprod.lab.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.breakmyprod.lab.adapter.out.fault.ConnectionLeakFault;
import io.breakmyprod.lab.adapter.out.fault.DeadlockFault;
import io.breakmyprod.lab.adapter.out.fault.MemoryLeakFault;
import io.breakmyprod.lab.adapter.out.fault.MissingTimeoutFault;
import io.breakmyprod.lab.adapter.out.fault.RecyclableDataSource;
import io.breakmyprod.lab.adapter.out.fault.SimulatedGateway;
import io.breakmyprod.lab.shop.CartCache;
import io.breakmyprod.lab.shop.OrderStore;
import io.breakmyprod.lab.shop.PaymentDispatcher;
import io.breakmyprod.lab.shop.StockTransfer;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.CustomizableThreadFactory;

/** Builds the shop and the faults that can hit it. Every resource is small and bounded. */
@Configuration(proxyBeanMethods = false)
class ShopConfiguration {

    private static final int POOL_SIZE = 3;
    private static final int PAYMENT_WORKERS = 4;

    @Bean
    MemoryLeakFault memoryLeakFault() {
        return new MemoryLeakFault(new CartCache());
    }

    @Bean
    DeadlockFault deadlockFault() {
        return new DeadlockFault(new StockTransfer());
    }

    @Bean
    RecyclableDataSource shopDataSource() {
        return new RecyclableDataSource(ShopConfiguration::newPool);
    }

    @Bean
    ConnectionLeakFault connectionLeakFault(RecyclableDataSource shopDataSource) {
        return new ConnectionLeakFault(shopDataSource, new OrderStore(shopDataSource));
    }

    @Bean(destroyMethod = "shutdownNow")
    ThreadPoolExecutor paymentWorkers() {
        return new ThreadPoolExecutor(PAYMENT_WORKERS, PAYMENT_WORKERS, 0, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(), new CustomizableThreadFactory("payment-worker-"));
    }

    @Bean
    MissingTimeoutFault missingTimeoutFault(ThreadPoolExecutor paymentWorkers) {
        SimulatedGateway gateway = new SimulatedGateway();
        return new MissingTimeoutFault(gateway, new PaymentDispatcher(gateway, paymentWorkers), paymentWorkers);
    }

    private static HikariDataSource newPool() {
        HikariConfig config = new HikariConfig();
        config.setPoolName("shop-pool");
        config.setJdbcUrl("jdbc:h2:mem:shop;DB_CLOSE_DELAY=-1;"
                + "INIT=CREATE TABLE IF NOT EXISTS orders (id VARCHAR(60)\\, customer VARCHAR(60) NOT NULL)");
        config.setMaximumPoolSize(POOL_SIZE);
        config.setConnectionTimeout(300);
        return new HikariDataSource(config);
    }
}
