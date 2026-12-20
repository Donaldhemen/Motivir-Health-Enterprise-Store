package com.motivir.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.motivir.store.user.domain.User;
import com.motivir.store.user.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "app.jwt.secret=integration-test-secret-that-is-at-least-32-bytes",
        "app.jwt.expiration-minutes=60"
})
class AuthIntegrationTest {

    static {
        System.setProperty("DB_PASSWORD", "MotivirTestDb2026!");
    }

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void registerThenLoginThenReadOwnProfile() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ada Obi","email":"ada.integration@example.com","phone":"08012345678","password":"Password123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty());

        User saved = userRepository.findByEmailIgnoreCase("ada.integration@example.com").orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("$2");
        assertThat(saved.getPasswordHash()).isNotEqualTo("Password123");
        assertThat(passwordEncoder.matches("Password123", saved.getPasswordHash())).isTrue();

        String token = login("ada.integration@example.com", "Password123");

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada.integration@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void customerTokenCannotAccessAdminEndpoints() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bola","email":"bola.integration@example.com","password":"Password123"}
                                """))
                .andExpect(status().isCreated());

        String token = login("bola.integration@example.com", "Password123");

        mockMvc.perform(get("/api/v1/admin/products").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void adminCanAccessAdminEndpoints() throws Exception {
        User admin = new User(
                "Admin", "admin.integration@example.com", null, passwordEncoder.encode("Password123"),
                com.motivir.store.user.domain.Role.ADMIN);
        userRepository.save(admin);

        String token = login("admin.integration@example.com", "Password123");

        mockMvc.perform(get("/api/v1/admin/products").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void concurrentRegistrationsWithSameEmailCreateExactlyOneAccount() throws Exception {
        String email = "concurrent-" + UUID.randomUUID() + "@example.com";
        String firstPayload = "{\"name\":\"Concurrent One\",\"email\":\"" + email
                + "\",\"password\":\"Password123\"}";
        String secondPayload = "{\"name\":\"Concurrent Two\",\"email\":\"" + email
                + "\",\"password\":\"Password123\"}";

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        List<HttpResult> results;
        try (var executor = Executors.newFixedThreadPool(2)) {
            Future<HttpResult> first = executor.submit(
                    () -> registerConcurrently(firstPayload, ready, start));
            Future<HttpResult> second = executor.submit(
                    () -> registerConcurrently(secondPayload, ready, start));

            assertThat(ready.await(10, TimeUnit.SECONDS))
                    .as("both registration requests should be ready")
                    .isTrue();
            start.countDown();

            results = List.of(
                    first.get(60, TimeUnit.SECONDS),
                    second.get(60, TimeUnit.SECONDS));
        }

        assertThat(results.stream().map(HttpResult::status))
                .containsExactlyInAnyOrder(201, 409);

        HttpResult created = results.stream()
                .filter(result -> result.status() == 201)
                .findFirst()
                .orElseThrow();
        assertThat(JsonPath.read(created.body(), "$.token").toString()).isNotBlank();

        HttpResult conflict = results.stream()
                .filter(result -> result.status() == 409)
                .findFirst()
                .orElseThrow();
        assertThat(JsonPath.read(conflict.body(), "$.code").toString()).isEqualTo("EMAIL_TAKEN");

        Integer accounts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
        assertThat(accounts).isEqualTo(1);
    }

    private HttpResult registerConcurrently(
            String payload, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting for the concurrent start signal");
        }
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andReturn();
        return new HttpResult(
                result.getResponse().getStatus(),
                result.getResponse().getContentAsString());
    }

    private record HttpResult(int status, String body) {
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }
}
