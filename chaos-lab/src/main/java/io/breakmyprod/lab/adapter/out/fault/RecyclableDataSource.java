package io.breakmyprod.lab.adapter.out.fault;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;
import org.springframework.jdbc.datasource.AbstractDataSource;

/** A data source whose pool can be thrown away and rebuilt, which is how leaked connections are recovered. */
public class RecyclableDataSource extends AbstractDataSource implements AutoCloseable {

    private final Supplier<HikariDataSource> factory;
    private volatile HikariDataSource current;

    public RecyclableDataSource(Supplier<HikariDataSource> factory) {
        this.factory = factory;
        this.current = factory.get();
    }

    @Override
    public Connection getConnection() throws SQLException {
        return current.getConnection();
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return getConnection();
    }

    HikariPoolMXBean pool() {
        return current.getHikariPoolMXBean();
    }

    int capacity() {
        return current.getMaximumPoolSize();
    }

    void recycle() {
        HikariDataSource leaked = current;
        current = factory.get();
        leaked.close();
    }

    @Override
    public void close() {
        current.close();
    }
}
