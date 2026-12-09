package com.motivir.store.catalogue.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.motivir.store.catalogue.domain.StockStatus;
import com.motivir.store.catalogue.dto.AdminProductRequest;
import com.motivir.store.catalogue.dto.AdminProductResponse;
import com.motivir.store.catalogue.dto.UpdateProductPriceRequest;
import com.motivir.store.catalogue.dto.UpdateProductStockRequest;
import com.motivir.store.catalogue.service.ProductService;
import com.motivir.store.common.dto.PageResponse;
import com.motivir.store.common.error.GlobalExceptionHandler;
import com.motivir.store.config.AppProperties;
import com.motivir.store.config.SecurityConfig;
import com.motivir.store.security.JwtService;
import java.math.BigDecimal;
import java.util.List;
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

@WebMvcTest(controllers = AdminProductController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(AppProperties.class)
class AdminProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void unauthenticatedAdminProductRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/products"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerCannotAccessAdminProductsAndReceives403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/products"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminListProductsReturnsPaginatedAdminFieldsIncludingExactStock() throws Exception {
        AdminProductResponse item = adminResponse(1L, "MHE-FG-001", 24, true);
        when(productService.listAdminProducts("1", "gun", true, "newest", 0, 20))
                .thenReturn(new PageResponse<>(List.of(item), 0, 20, 1L, 1));

        mockMvc.perform(get("/api/v1/admin/products")
                        .param("category", "1")
                        .param("q", "gun")
                        .param("active", "true")
                        .param("sort", "newest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].stock").value(24))
                .andExpect(jsonPath("$.content[0].active").value(true))
                .andExpect(jsonPath("$.content[0].sku").value("MHE-FG-001"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCreateProductReturns201() throws Exception {
        when(productService.createProduct(any(AdminProductRequest.class)))
                .thenReturn(adminResponse(9L, "MHE-PM-009", 10, true));

        String body = """
                {
                  "name": "New Pulse Massager",
                  "description": "Relief unit",
                  "price": 28000.00,
                  "stock": 10,
                  "imageUrl": "/images/pulse.jpg",
                  "categoryId": 2,
                  "sku": "MHE-PM-009",
                  "active": true
                }
                """;

        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.sku").value("MHE-PM-009"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCreateInvalidProductReturnsStandardValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"price\":0,\"stock\":-1,\"categoryId\":null,\"sku\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[*].field", hasItem("name")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminUpdateProductReturns200() throws Exception {
        when(productService.updateProduct(eq(5L), any(AdminProductRequest.class)))
                .thenReturn(adminResponse(5L, "MHE-FG-005", 7, false));

        String body = """
                {
                  "name": "Updated Fascial Gun",
                  "description": "Updated",
                  "price": 70000.00,
                  "stock": 7,
                  "imageUrl": "/images/gun.jpg",
                  "categoryId": 1,
                  "sku": "MHE-FG-005",
                  "active": false
                }
                """;

        mockMvc.perform(put("/api/v1/admin/products/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminUpdatePriceReturns200WithNewPrice() throws Exception {
        AdminProductResponse response = new AdminProductResponse(
                5L, "Gun", "Desc", new BigDecimal("69999.90"), 7, StockStatus.IN_STOCK,
                "/images/gun.jpg", 1L, "Fascial guns", "MHE-FG-005", true, 0L);
        when(productService.updatePrice(eq(5L), any(UpdateProductPriceRequest.class))).thenReturn(response);

        mockMvc.perform(patch("/api/v1/admin/products/5/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":69999.90}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(69999.90));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminUpdateStockReturns200WithNewStock() throws Exception {
        AdminProductResponse response = new AdminProductResponse(
                5L, "Gun", "Desc", new BigDecimal("65000.00"), 0, StockStatus.OUT_OF_STOCK,
                "/images/gun.jpg", 1L, "Fascial guns", "MHE-FG-005", true, 0L);
        when(productService.updateStock(eq(5L), any(UpdateProductStockRequest.class))).thenReturn(response);

        mockMvc.perform(patch("/api/v1/admin/products/5/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stock\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(0))
                .andExpect(jsonPath("$.stockStatus").value("OUT_OF_STOCK"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminDeleteProductReturns204AndDelegatesToService() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/products/8"))
                .andExpect(status().isNoContent());

        verify(productService).deleteOrHideProduct(8L);
    }

    private static AdminProductResponse adminResponse(Long id, String sku, int stock, boolean active) {
        return new AdminProductResponse(
                id,
                "Motivir ProDeep Fascial Gun",
                "Deep tissue gun",
                new BigDecimal("65000.00"),
                stock,
                StockStatus.fromStock(stock),
                "/images/gun.jpg",
                1L,
                "Fascial guns",
                sku,
                active,
                0L);
    }
}
