package com.motivir.store.catalogue.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.motivir.store.catalogue.dto.CategoryRequest;
import com.motivir.store.catalogue.dto.CategoryResponse;
import com.motivir.store.catalogue.service.CategoryService;
import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import com.motivir.store.common.error.GlobalExceptionHandler;
import com.motivir.store.config.AppProperties;
import com.motivir.store.config.SecurityConfig;
import com.motivir.store.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AdminCategoryController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(AppProperties.class)
class AdminCategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryService categoryService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void unauthenticatedAdminCategoryRequestReturns401() throws Exception {
        mockMvc.perform(post("/api/v1/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Neck massagers\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerCannotManageCategoriesAndReceives403() throws Exception {
        mockMvc.perform(post("/api/v1/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Neck massagers\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCreateCategoryReturns201() throws Exception {
        when(categoryService.create(any(CategoryRequest.class)))
                .thenReturn(new CategoryResponse(6L, "Neck massagers"));

        mockMvc.perform(post("/api/v1/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Neck massagers\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.name").value("Neck massagers"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCreateBlankCategoryReturnsStandardValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[*].field", hasItem("name")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminUpdateCategoryReturns200() throws Exception {
        when(categoryService.update(eq(2L), any(CategoryRequest.class)))
                .thenReturn(new CategoryResponse(2L, "Updated category"));

        mockMvc.perform(put("/api/v1/admin/categories/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated category\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.name").value("Updated category"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminDeleteNonEmptyCategoryReturns409CategoryNotEmpty() throws Exception {
        doThrow(new ApiException(HttpStatus.CONFLICT, ErrorCode.CATEGORY_NOT_EMPTY, "Category has products"))
                .when(categoryService).delete(1L);

        mockMvc.perform(delete("/api/v1/admin/categories/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_NOT_EMPTY"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminDeleteEmptyCategoryReturns204() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/categories/4"))
                .andExpect(status().isNoContent());

        verify(categoryService).delete(4L);
    }
}
