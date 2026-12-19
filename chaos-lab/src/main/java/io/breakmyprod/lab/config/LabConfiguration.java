package io.breakmyprod.lab.config;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import io.breakmyprod.lab.adapter.in.rest.LabTokenFilter;
import io.breakmyprod.lab.adapter.out.logs.RecentLogs;
import io.breakmyprod.lab.adapter.out.source.ClasspathSourceCatalog;
import io.breakmyprod.lab.adapter.out.threads.JvmThreadInspector;
import io.breakmyprod.lab.application.BreakShopService;
import io.breakmyprod.lab.application.ObserveShopService;
import io.breakmyprod.lab.application.port.out.Fault;
import io.breakmyprod.lab.application.port.out.HealthProbe;
import io.breakmyprod.lab.application.port.out.LogReader;
import java.time.Clock;
import java.util.List;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableConfigurationProperties(LabProperties.class)
class LabConfiguration {

    private static final String SHOP_LOGGER = "io.breakmyprod.lab.shop";
    private static final int LOG_LINES = 40;

    @Bean(destroyMethod = "stop")
    RecentLogs recentLogs() {
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        RecentLogs logs = new RecentLogs(LOG_LINES);
        logs.setContext(context);
        logs.start();
        Logger shopLogger = context.getLogger(SHOP_LOGGER);
        shopLogger.addAppender(logs);
        return logs;
    }

    @Bean
    BreakShopService breakShopService(List<Fault> faults, LogReader logs, LabProperties properties) {
        return new BreakShopService(faults, logs, properties.maxFaultAge(), Clock.systemUTC());
    }

    @Bean
    ObserveShopService observeShopService(List<HealthProbe> probes, LogReader logs) {
        return new ObserveShopService(probes, logs, new JvmThreadInspector(),
                new ClasspathSourceCatalog(List.of("CartCache", "StockTransfer", "OrderStore", "PaymentDispatcher")));
    }

    @Bean
    FilterRegistrationBean<LabTokenFilter> labTokenFilter(LabProperties properties) {
        FilterRegistrationBean<LabTokenFilter> registration =
                new FilterRegistrationBean<>(new LabTokenFilter(properties.token()));
        registration.addUrlPatterns("/internal/*");
        return registration;
    }
}
