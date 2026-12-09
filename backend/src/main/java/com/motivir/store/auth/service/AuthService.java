package com.motivir.store.auth.service;

import com.motivir.store.auth.dto.AuthResponse;
import com.motivir.store.auth.dto.LoginRequest;
import com.motivir.store.auth.dto.RegisterRequest;
import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import com.motivir.store.security.JwtService;
import com.motivir.store.security.LoginRateLimiter;
import com.motivir.store.user.domain.Role;
import com.motivir.store.user.domain.User;
import com.motivir.store.user.repository.UserRepository;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter loginRateLimiter;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            LoginRateLimiter loginRateLimiter) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginRateLimiter = loginRateLimiter;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    ErrorCode.EMAIL_TAKEN,
                    "An account with this email already exists");
        }

        User user = new User(
                request.name().trim(),
                email,
                normalizePhone(request.phone()),
                passwordEncoder.encode(request.password()),
                Role.CUSTOMER);
        User saved;
        try {
            saved = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (isUniqueViolation(ex)) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        ErrorCode.EMAIL_TAKEN,
                        "An account with this email already exists");
            }
            throw ex;
        }
        String token = jwtService.generateToken(saved);
        return AuthResponse.of(token, jwtService.expirationSeconds(), saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        loginRateLimiter.registerAttempt(email);

        Optional<User> found = userRepository.findByEmailIgnoreCase(email);
        if (found.isEmpty() || !passwordEncoder.matches(request.password(), found.get().getPasswordHash())) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    ErrorCode.UNAUTHENTICATED,
                    "Invalid email or password");
        }

        User user = found.get();
        loginRateLimiter.reset(email);
        String token = jwtService.generateToken(user);
        return AuthResponse.of(token, jwtService.expirationSeconds(), user);
    }

    private static boolean isUniqueViolation(Throwable error) {
        Throwable cause = error;
        while (cause != null) {
            if (cause instanceof SQLException sqlException
                    && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    static String normalizePhone(String phone) {
        if (phone == null) {
            return null;
        }
        String trimmed = phone.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
