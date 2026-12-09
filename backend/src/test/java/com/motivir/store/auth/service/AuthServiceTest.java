package com.motivir.store.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.motivir.store.auth.dto.AuthResponse;
import com.motivir.store.auth.dto.LoginRequest;
import com.motivir.store.auth.dto.RegisterRequest;
import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import com.motivir.store.config.JwtProperties;
import com.motivir.store.security.JwtService;
import com.motivir.store.security.LoginRateLimiter;
import com.motivir.store.user.domain.Role;
import com.motivir.store.user.domain.User;
import com.motivir.store.user.repository.UserRepository;
import java.sql.SQLException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class AuthServiceTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes-long!!";

    private final UserRepository userRepository = org.mockito.Mockito.mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final JwtService jwtService = new JwtService(new JwtProperties(SECRET, 60));
    private final LoginRateLimiter rateLimiter = new LoginRateLimiter();
    private final AuthService authService =
            new AuthService(userRepository, passwordEncoder, jwtService, rateLimiter);

    @Test
    void registerHashesPasswordNormalizesEmailAndReturnsToken() {
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 7L);
            return saved;
        });

        AuthResponse response = authService.register(
                new RegisterRequest("  Ada Obi  ", "  Ada@Example.com ", "08012345678", "Password123"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User saved = captor.getValue();

        assertThat(saved.getEmail()).isEqualTo("ada@example.com");
        assertThat(saved.getName()).isEqualTo("Ada Obi");
        assertThat(saved.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(saved.getPasswordHash()).isNotEqualTo("Password123");
        assertThat(passwordEncoder.matches("Password123", saved.getPasswordHash())).isTrue();
        assertThat(response.token()).isNotBlank();
        assertThat(jwtService.parse(response.token())).isPresent();
        assertThat(response.user().email()).isEqualTo("ada@example.com");
    }

    @Test
    void registerRejectsDuplicateEmailWithConflict() {
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Ada", "ada@example.com", null, "Password123")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.EMAIL_TAKEN);
                });

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void loginReturnsTokenForValidCredentials() {
        User stored = userWithId(9L, "ada@example.com", Role.CUSTOMER, "Password123");
        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(stored));

        AuthResponse response = authService.login(new LoginRequest("Ada@Example.com", "Password123"));

        assertThat(response.token()).isNotBlank();
        assertThat(jwtService.parse(response.token()).get().email()).isEqualTo("ada@example.com");
    }

    @Test
    void loginRejectsWrongPasswordWithUnauthenticated() {
        User stored = userWithId(9L, "ada@example.com", Role.CUSTOMER, "Password123");
        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ada@example.com", "wrong-password")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.UNAUTHENTICATED);
                });
    }

    @Test
    void loginRejectsUnknownEmailWithUnauthenticated() {
        when(userRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost@example.com", "Password123")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
    }

    @Test
    void repeatedFailedLoginsAreRateLimited() {
        User stored = userWithId(9L, "ada@example.com", Role.CUSTOMER, "Password123");
        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(stored));

        for (int i = 0; i < rateLimiter.maxAttempts(); i++) {
            assertThatThrownBy(() -> authService.login(new LoginRequest("ada@example.com", "wrong")))
                    .isInstanceOf(ApiException.class)
                    .satisfies(ex -> assertThat(((ApiException) ex).getStatus())
                            .isEqualTo(HttpStatus.UNAUTHORIZED));
        }

        assertThatThrownBy(() -> authService.login(new LoginRequest("ada@example.com", "wrong")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.RATE_LIMITED);
                });
    }

    @Test
    void registerTranslatesUniqueConstraintViolationToConflict() {
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException(
                "duplicate key", new SQLException("duplicate key value violates unique constraint", "23505")));

        assertThatThrownBy(() -> authService.register(
                        new RegisterRequest("Ada", "ada@example.com", null, "Password123")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.EMAIL_TAKEN);
                    assertThat(apiEx.getMessage()).isEqualTo("An account with this email already exists");
                });
    }

    @Test
    void registerRethrowsNonUniqueIntegrityViolations() {
        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException(
                "null value", new SQLException("null value in column violates not-null constraint", "23502")));

        assertThatThrownBy(() -> authService.register(
                        new RegisterRequest("Ada", "ada@example.com", null, "Password123")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private User userWithId(Long id, String email, Role role, String rawPassword) {
        User user = new User("Ada", email, null, passwordEncoder.encode(rawPassword), role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
