package com.motivir.store.user.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.motivir.store.common.error.GlobalExceptionHandler;
import com.motivir.store.config.AppProperties;
import com.motivir.store.config.SecurityConfig;
import com.motivir.store.security.JwtService;
import com.motivir.store.user.domain.Role;
import com.motivir.store.user.dto.UpdateProfileRequest;
import com.motivir.store.user.dto.UserProfileResponse;
import com.motivir.store.user.service.UserService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = UserController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(AppProperties.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void getProfileRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    @WithMockUser(username = "ada@example.com")
    void getProfileReturnsCurrentUser() throws Exception {
        when(userService.getProfile("ada@example.com")).thenReturn(profile("Ada Obi", "08012345678"));

        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.name").value("Ada Obi"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    @WithMockUser(username = "ada@example.com")
    void updateProfileReturnsUpdatedUser() throws Exception {
        when(userService.updateProfile(eq("ada@example.com"), any(UpdateProfileRequest.class)))
                .thenReturn(profile("Ada Obi", "+2348012345678"));

        mockMvc.perform(put("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ada Obi","phone":"+2348012345678"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ada Obi"))
                .andExpect(jsonPath("$.phone").value("+2348012345678"));

        verify(userService).updateProfile(eq("ada@example.com"), any(UpdateProfileRequest.class));
    }

    @Test
    @WithMockUser(username = "ada@example.com")
    void updateProfileWithBlankNameReturnsValidationError() throws Exception {
        mockMvc.perform(put("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","phone":"08012345678"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[*].field", hasItem("name")));
    }

    @Test
    @WithMockUser(username = "ada@example.com")
    void updateProfileWithInvalidPhoneReturnsValidationError() throws Exception {
        mockMvc.perform(put("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ada","phone":"12345"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[*].field", hasItem("phone")));
    }

    private static UserProfileResponse profile(String name, String phone) {
        return new UserProfileResponse(
                1L, name, "ada@example.com", phone, Role.CUSTOMER, Instant.parse("2026-12-09T00:00:00Z"));
    }
}
