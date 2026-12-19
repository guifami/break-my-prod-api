package io.breakmyprod.lab.shop;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Saves orders in the shop database. */
public class OrderStore {

    private static final Logger LOG = LoggerFactory.getLogger(OrderStore.class);

    private final DataSource dataSource;

    public OrderStore(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void save(String orderId, String customer) throws SQLException {
        try {
            Connection connection = dataSource.getConnection();
            PreparedStatement insert = connection.prepareStatement("INSERT INTO orders (id, customer) VALUES (?, ?)");
            insert.setString(1, orderId);
            insert.setString(2, customer);
            insert.executeUpdate();
            insert.close();
            connection.close();
        } catch (SQLException failure) {
            LOG.error("Order {} was not saved: {}", orderId, failure.getMessage());
            throw failure;
        }
    }
}
