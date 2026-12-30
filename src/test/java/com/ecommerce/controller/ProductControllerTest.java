package com.ecommerce.controller;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.security.SecurityConfig;
import com.ecommerce.security.error.AuthEntryPointJwt;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetailsService;
import com.ecommerce.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class})
class ProductControllerTest {

    private static final ProductResponse RESPONSE = new ProductResponse(10L, "Novel", null, "A long story", 3,
            new BigDecimal("19.99"), new BigDecimal("15"), new BigDecimal("16.99"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void searchingIsPublic() throws Exception {
        when(productService.getAllProducts("nov", null, 0, 10, "productId", "asc"))
                .thenReturn(new PageResponse<>(List.of(RESPONSE), 0, 10, 1, 1));

        mockMvc.perform(get("/public/products/keyword/nov"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].productName").value("Novel"));
    }
}
