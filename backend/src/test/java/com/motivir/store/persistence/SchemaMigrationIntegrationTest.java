package com.motivir.store.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.jwt.secret=test-only-jwt-secret-with-at-least-32-bytes")
@Testcontainers(disabledWithoutDocker = true)
class SchemaMigrationIntegrationTest {

    static {
        System.setProperty("DB_PASSWORD", "MotivirTestDb2026!");
    }

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayCreatesAllNineTablesAndSeedsCategoriesAndAllStatesWithoutSampleProducts() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT tablename FROM pg_tables WHERE schemaname = 'public'",
                String.class);

        assertThat(tables).contains(
                "users",
                "categories",
                "products",
                "carts",
                "cart_items",
                "orders",
                "order_items",
                "payments",
                "shipping_fees");

        List<String> categories = jdbcTemplate.queryForList(
                "SELECT name FROM categories ORDER BY id",
                String.class);
        assertThat(categories).containsExactly(
                "Fascial guns",
                "Pulse massagers",
                "Eye massagers",
                "Foot massagers",
                "Robotic massage chairs");

        Integer stateCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM shipping_fees WHERE fee = 0.00",
                Integer.class);
        assertThat(stateCount).isEqualTo(37);

        Integer productCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM products", Integer.class);
        assertThat(productCount).isZero();
    }

    @Test
    void databaseEnforcesProductCheckConstraintsAndUniqueEmailAndCartProductPair() {
        Long categoryId = jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE name = 'Fascial guns'",
                Long.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO products (name, price, stock, category_id, sku) VALUES ('Bad Stock', 1000.00, -1, ?, 'SKU-BAD-1')",
                categoryId))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO products (name, price, stock, category_id, sku) VALUES ('Zero Price', 0.00, 1, ?, 'SKU-BAD-2')",
                categoryId))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbcTemplate.update(
                "INSERT INTO users (name, email, password_hash, role) VALUES ('Ada', 'ada@example.com', 'hash', 'CUSTOMER')");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO users (name, email, password_hash, role) VALUES ('Ada 2', 'ada@example.com', 'hash', 'CUSTOMER')"))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbcTemplate.update(
                "INSERT INTO products (name, price, stock, category_id, sku) VALUES ('Gun', 45000.00, 5, ?, 'SKU-OK-1')",
                categoryId);
        Long userId = jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = 'ada@example.com'", Long.class);
        Long productId = jdbcTemplate.queryForObject("SELECT id FROM products WHERE sku = 'SKU-OK-1'", Long.class);

        jdbcTemplate.update("INSERT INTO carts (user_id) VALUES (?)", userId);
        Long cartId = jdbcTemplate.queryForObject("SELECT id FROM carts WHERE user_id = ?", Long.class, userId);

        jdbcTemplate.update(
                "INSERT INTO cart_items (cart_id, product_id, quantity) VALUES (?, ?, 1)",
                cartId,
                productId);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO cart_items (cart_id, product_id, quantity) VALUES (?, ?, 2)",
                cartId,
                productId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @AfterEach
    void cleanupTestData() {
        jdbcTemplate.update("DELETE FROM cart_items");
        jdbcTemplate.update("DELETE FROM carts");
        jdbcTemplate.update("DELETE FROM products");
        jdbcTemplate.update("DELETE FROM users");
    }
}

