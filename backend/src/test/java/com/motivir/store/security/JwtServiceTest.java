package com.motivir.store.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.motivir.store.config.JwtProperties;
import com.motivir.store.user.domain.Role;
import com.motivir.store.user.domain.User;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes-long!!";

    private final JwtService jwtService = new JwtService(new JwtProperties(SECRET, 60));

    @Test
    void generateTokenCanBeParsedBackIntoClaims() {
        User user = userWithId(42L, "ada@example.com", Role.CUSTOMER);

        String token = jwtService.generateToken(user);
        Optional<JwtService.JwtClaims> parsed = jwtService.parse(token);

        assertThat(parsed).isPresent();
        assertThat(parsed.get().userId()).isEqualTo(42L);
        assertThat(parsed.get().email()).isEqualTo("ada@example.com");
        assertThat(parsed.get().role()).isEqualTo(Role.CUSTOMER);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService expiredService = new JwtService(new JwtProperties(SECRET, -5));
        String expiredToken = expiredService.generateToken(userWithId(1L, "ada@example.com", Role.CUSTOMER));

        assertThat(expiredService.parse(expiredToken)).isEmpty();
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtService.generateToken(userWithId(1L, "ada@example.com", Role.CUSTOMER));
        int index = token.lastIndexOf('.') + 2;
        char original = token.charAt(index);
        String tampered = token.substring(0, index) + (original == 'A' ? 'B' : 'A') + token.substring(index + 1);

        assertThat(jwtService.parse(tampered)).isEmpty();
        assertThat(jwtService.parse("not-a-token")).isEmpty();
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        JwtService otherService =
                new JwtService(new JwtProperties("another-secret-key-with-at-least-32-bytes!!", 60));
        String otherToken = otherService.generateToken(userWithId(1L, "ada@example.com", Role.ADMIN));

        assertThat(jwtService.parse(otherToken)).isEmpty();
    }

    @Test
    void generatingTokenWithoutConfiguredSecretFails() {
        JwtService unconfigured = new JwtService(new JwtProperties("", 60));

        assertThatThrownBy(() -> unconfigured.generateToken(userWithId(1L, "ada@example.com", Role.CUSTOMER)))
                .isInstanceOf(IllegalStateException.class);
    }

    private static User userWithId(Long id, String email, Role role) {
        User user = new User("Ada", email, null, "hash", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
