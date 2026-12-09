package com.motivir.store.catalogue.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.motivir.store.catalogue.domain.StockStatus;
import com.motivir.store.catalogue.dto.ProductResponse;
import com.motivir.store.catalogue.service.ProductService;
import com.motivir.store.common.dto.PageResponse;
import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ProductController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(AppProperties.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void publicListProductsReturnsPaginatedResultsWithoutExactStock() throws Exception {
        ProductResponse item = new ProductResponse(
                1L,
                "Motivir ProDeep Fascial Gun",
                "Deep tissue gun",
                new BigDecimal("65000.00"),
                StockStatus.IN_STOCK,
                "/images/gun.jpg",
                1L,
                "Fascial guns",
                "MHE-FG-001");
        PageResponse<ProductResponse> response = new PageResponse<>(List.of(item), 0, 20, 1L, 1);

        when(productService.listPublicProducts("1", "gun", "price_asc", 0, 20)).thenReturn(response);

        mockMvc.perform(get("/api/v1/products")
                        .param("category", "1")
                        .param("q", "gun")
                        .param("sort", "price_asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Motivir ProDeep Fascial Gun"))
                .andExpect(jsonPath("$.content[0].stockStatus").value("IN_STOCK"))
                .andExpect(jsonPath("$.content[0].stock").doesNotExist());
    }

    @Test
    void publicGetProductReturnsDetailsOr404() throws Exception {
        ProductResponse item = new ProductResponse(
                3L,
                "Motivir CalmView Eye Massager",
                "Warm compress",
                new BigDecimal("42000.00"),
                StockStatus.LOW_STOCK,
                "/images/eye.jpg",
                3L,
                "Eye massagers",
                "MHE-EM-001");
        when(productService.getPublicProduct(3L)).thenReturn(item);
        when(productService.getPublicProduct(999L))
                .thenThrow(new ApiException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Product not found"));

        mockMvc.perform(get("/api/v1/products/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.stockStatus").value("LOW_STOCK"));

        mockMvc.perform(get("/api/v1/products/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
