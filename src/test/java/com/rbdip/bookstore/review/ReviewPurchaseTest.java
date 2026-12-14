package com.rbdip.bookstore.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.purchase.PurchaseLookup;
import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

class ReviewPurchaseTest extends AbstractIntegrationTest {

    @Autowired
    private PurchaseLookup purchaseLookup;

    @Test
    void matchesTheCustomerAndTheSpecificPurchasedProduct() {
        Long purchasedId = insertProduct("Purchased Book");
        Long otherId = insertProduct("Other Book");
        Long customerId = jdbcTemplate.queryForObject("""
                INSERT INTO customers (first_name, last_name) VALUES ('Ada', ' Lovelace') RETURNING id
                """, Long.class);
        Long orderId = jdbcTemplate.queryForObject("""
                INSERT INTO orders (customer_id) VALUES (?) RETURNING id
                """, Long.class, customerId);
        jdbcTemplate.update("INSERT INTO order_items (order_id, product_id) VALUES (?, ?)", orderId, purchasedId);

        assertThat(purchaseLookup.hasPurchase(purchasedId, "Ada  Lovelace")).isTrue();
        assertThat(purchaseLookup.hasPurchase(purchasedId, "Ada Lovelace")).isFalse();
        assertThat(purchaseLookup.hasPurchase(otherId, "Ada  Lovelace")).isFalse();
    }

    @Test
    void acceptsReviewsWithoutAPurchaseAndKeepsThePublicFormat() {
        String path = "/products/" + insertProduct("Book") + "/reviews";
        assertThat(restTemplate.postForEntity(path, Map.of("rating", 4), Map.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        var response = restTemplate.exchange(path, HttpMethod.GET, null,
                new ParameterizedTypeReference<List<Map<String, Object>>>() { });

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(Map.of("authorName", "anonymous", "rating", 4, "comment", ""));
    }

    private Long insertProduct(String name) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO products (name, price) VALUES (?, 15.00) RETURNING id
                """, Long.class, name);
    }
}
