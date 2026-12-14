package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

class OrderListingTest extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void listsOrdersWithAllLinesAndKeepsOrdersWithoutLinesInOneQuery() {
        jdbcTemplate.update("INSERT INTO customers (first_name, last_name) VALUES ('Ada', 'Lovelace')");
        jdbcTemplate.update("""
                INSERT INTO orders (customer_id)
                SELECT customers.id FROM customers CROSS JOIN generate_series(1, 21)
                """);
        jdbcTemplate.update("INSERT INTO products (name, price) VALUES ('Book', 15.00)");
        jdbcTemplate.update("""
                INSERT INTO order_items (order_id, product_id, quantity)
                SELECT o.id, p.id, q.quantity
                FROM orders o CROSS JOIN products p CROSS JOIN (VALUES (1), (2)) q(quantity)
                WHERE o.id < (SELECT MAX(id) FROM orders)
                """);
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        var response = restTemplate.exchange("/orders", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<Map<String, Object>>>() { });

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(21)
                .allSatisfy(order -> assertThat(order).containsEntry("customerFullName", "Ada Lovelace"));
        List<?> expectedItems = List.of(Map.of("productName", "Book", "quantity", 1),
                Map.of("productName", "Book", "quantity", 2));
        assertThat(response.getBody()).filteredOn(order -> order.get("items").equals(expectedItems)).hasSize(20);
        assertThat(response.getBody()).filteredOn(order -> order.get("items").equals(List.of())).hasSize(1);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }
}
