package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

class OrderNormalizationTest extends AbstractIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Test
    void backfillsExistingOrdersAndReusesMatchingProducts() {
        String schema = "lab2_upgrade_test";
        try {
            Flyway.configure().dataSource(dataSource).schemas(schema).target("1").load().migrate();
            jdbcTemplate.update("""
                    INSERT INTO lab2_upgrade_test.products (name, price) VALUES
                    ('Book', 15.00), ('Book', 12.50), ('Book', 12.50)
                    """);
            jdbcTemplate.update("""
                    INSERT INTO lab2_upgrade_test.orders (customer_full_name, customer_address, customer_phone)
                    VALUES ('Anna', 'Address', NULL), ('Anna', 'Address', NULL), ('Anna', NULL, NULL)
                    """);
            jdbcTemplate.update("""
                    INSERT INTO lab2_upgrade_test.order_items (order_id, product_name, product_price, quantity)
                    VALUES (1, 'Book', 12.50, 2), (2, 'Out of print', 8.00, 3), (3, 'Out of print', 8.00, 1)
                    """);

            Flyway.configure().dataSource(dataSource).schemas(schema).target("2").load().migrate();

            assertThat(jdbcTemplate.queryForList("""
                    SELECT customer_id FROM lab2_upgrade_test.orders ORDER BY id
                    """, Long.class)).hasSize(3).satisfies(ids -> {
                        assertThat(ids.get(1)).isEqualTo(ids.get(0));
                        assertThat(ids.get(2)).isNotEqualTo(ids.get(0));
                    });
            assertThat(jdbcTemplate.queryForObject("""
                    SELECT product_id FROM lab2_upgrade_test.order_items WHERE id = 1
                    """, Long.class)).isEqualTo(2L);
            assertThat(jdbcTemplate.queryForObject("""
                    SELECT COUNT(*) FROM lab2_upgrade_test.products WHERE name = 'Out of print'
                    """, Long.class)).isEqualTo(1L);
            assertThat(jdbcTemplate.queryForList("""
                    SELECT p.price FROM lab2_upgrade_test.order_items i
                    JOIN lab2_upgrade_test.products p ON p.id = i.product_id ORDER BY i.id
                    """, BigDecimal.class)).containsExactly(new BigDecimal("12.50"),
                        new BigDecimal("8.00"), new BigDecimal("8.00"));
        } finally {
            jdbcTemplate.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    @Test
    void repeatedOrdersShareCustomerAndReferenceTheSelectedProduct() {
        Long product = jdbcTemplate.queryForObject("""
                INSERT INTO products (name, price) VALUES ('Book', 12.50) RETURNING id
                """, Long.class);
        var order = new CreateOrderRequest("Anna", "Address", null, "regular", null,
                List.of(new CreateOrderRequest.Item(product, null)));

        assertThat(restTemplate.postForEntity("/orders", order, Map.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(restTemplate.postForEntity("/orders", order, Map.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customers", Long.class)).isEqualTo(1L);
        assertThat(jdbcTemplate.queryForList("SELECT product_id FROM order_items", Long.class))
                .containsExactly(product, product);
        assertThat(jdbcTemplate.queryForList("SELECT quantity FROM order_items", Integer.class))
                .containsExactly(1, 1);
    }
}
