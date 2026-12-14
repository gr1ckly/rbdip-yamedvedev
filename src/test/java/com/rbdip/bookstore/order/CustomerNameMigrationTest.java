package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.BookstoreApplication;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class CustomerNameMigrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void keepsServingReadsAndWritesWhileContractRuns() throws Exception {
        var source = new PGSimpleDataSource();
        source.setUrl(POSTGRES.getJdbcUrl());
        source.setUser(POSTGRES.getUsername());
        source.setPassword(POSTGRES.getPassword());
        var jdbc = new JdbcTemplate(source);
        Flyway.configure().dataSource(source).target("2").load().migrate();
        jdbc.update("INSERT INTO customers (full_name) VALUES ('Анна  Смирнова'), ('Мадонна')");
        Flyway.configure().dataSource(source).target("3").load().migrate();
        jdbc.update("INSERT INTO customers (full_name) VALUES ('Новый Клиент')");
        assertThat(jdbc.queryForObject("SELECT last_name FROM customers WHERE full_name = 'Новый Клиент'",
                String.class)).isEqualTo("Клиент");
        Flyway.configure().dataSource(source).target("5").load().migrate();
        assertThat(jdbc.queryForObject("SELECT last_name FROM customers WHERE first_name = 'Мадонна'",
                String.class)).isEmpty();

        try (var context = new SpringApplicationBuilder(BookstoreApplication.class).run(
                "--server.port=0", "--spring.flyway.target=5",
                "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                "--spring.datasource.username=" + POSTGRES.getUsername(),
                "--spring.datasource.password=" + POSTGRES.getPassword(),
                "--spring.jpa.properties.hibernate.generate_statistics=false")) {
            int port = ((ServletWebServerApplicationContext) context).getWebServer().getPort();
            var factory = new JdkClientHttpRequestFactory();
            factory.setReadTimeout(Duration.ofSeconds(5));
            var api = RestClient.builder().baseUrl("http://localhost:" + port).requestFactory(factory).build();
            Long productId = jdbc.queryForObject("""
                    INSERT INTO products (name, price) VALUES ('Book', 15.00) RETURNING id
                    """, Long.class);
            var order = new CreateOrderRequest("Анна  Смирнова", "Address", null, "regular", null,
                    List.of(new CreateOrderRequest.Item(productId, 1)));

            var ready = new CountDownLatch(3);
            var contracting = new CountDownLatch(1);
            var overlapping = new CountDownLatch(3);
            var pool = Executors.newFixedThreadPool(3);
            List<Future<?>> operations = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                operations.add(pool.submit(() -> {
                    placeAndReadOrder(api, order);
                    ready.countDown();
                    assertThat(contracting.await(10, TimeUnit.SECONDS)).isTrue();
                    overlapping.countDown();
                    for (int request = 0; request < 12; request++) {
                        placeAndReadOrder(api, order);
                    }
                    return null;
                }));
            }
            try {
                assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
                try (var blocker = source.getConnection(); var statement = blocker.createStatement()) {
                    blocker.setAutoCommit(false);
                    statement.execute("LOCK TABLE customers IN ACCESS SHARE MODE");
                    try (var migration = Executors.newSingleThreadExecutor()) {
                        var contract = migration.submit(() -> {
                            contracting.countDown();
                            Flyway.configure().dataSource(source).load().migrate();
                        });
                        try {
                            assertThat(overlapping.await(1, TimeUnit.SECONDS)).isTrue();
                        } finally {
                            blocker.commit();
                        }
                        contract.get(10, TimeUnit.SECONDS);
                    }
                }
                for (Future<?> operation : operations) {
                    operation.get(10, TimeUnit.SECONDS);
                }
                placeAndReadOrder(api, order);

                assertThat(jdbc.queryForList("""
                        SELECT column_name FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = 'customers'
                        """, String.class)).contains("first_name", "last_name").doesNotContain("full_name");
                assertThat(jdbc.queryForObject("""
                        SELECT COUNT(DISTINCT customer_id) FROM orders
                        """, Long.class)).isEqualTo(1L);
            } finally {
                pool.shutdownNow();
                assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
            }
        }
    }

    private static void placeAndReadOrder(RestClient api, CreateOrderRequest order) {
        assertThat(api.post().uri("/orders").body(order).retrieve().toBodilessEntity().getStatusCode().value())
                .isEqualTo(201);
        var orders = api.get().uri("/orders").retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() { });
        assertThat(orders).isNotEmpty().allSatisfy(row ->
                assertThat(row).containsEntry("customerFullName", order.customerFullName()));
    }
}
