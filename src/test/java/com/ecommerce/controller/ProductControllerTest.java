package com.ecommerce.controller;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.security.SecurityConfig;
import com.ecommerce.security.error.AuthEntryPointJwt;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetails;
import com.ecommerce.security.user.CustomUserDetailsService;
import com.ecommerce.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class})
class ProductControllerTest {

    private static final String BODY = """
            {"categoryId": 5, "productName": "Novel", "description": "A long story",
             "quantity": 3, "price": 19.99, "discount": 15}""";
    private static final ProductRequest REQUEST = new ProductRequest(
            5L, "Novel", "A long story", 3, new BigDecimal("19.99"), new BigDecimal("15"));
    private static final ProductResponse RESPONSE = new ProductResponse(10L, "Novel", null, "A long story", 3,
            new BigDecimal("19.99"), new BigDecimal("15"), new BigDecimal("16.99"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;
    @MockitoBean
    private AuthUtil authUtil;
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

    @Test
    void aSellerCanCreateAProduct() throws Exception {
        User seller = loggedIn(Role.SELLER);
        when(productService.createProduct(REQUEST, seller)).thenReturn(RESPONSE);

        mockMvc.perform(post("/seller/products").with(as(seller))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(10));
    }

    @Test
    void aCustomerCannotUseSellerOrAdminUrls() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);

        mockMvc.perform(post("/seller/products").with(as(customer))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/products/10").with(as(customer)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(productService);
    }

    @Test
    void createRejectsADiscountOverOneHundred() throws Exception {
        mockMvc.perform(post("/seller/products").with(as(loggedIn(Role.SELLER)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("15}", "101}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.discount").exists());
        verifyNoInteractions(productService);
    }

    @Test
    void aSellerCanUploadAnImage() throws Exception {
        User seller = loggedIn(Role.SELLER);
        MockMultipartFile image = new MockMultipartFile("image", "a.png", "image/png", new byte[]{1});
        when(productService.updateProductImage(10L, image, seller)).thenReturn(RESPONSE);

        mockMvc.perform(multipart(HttpMethod.PUT, "/seller/products/10/image").file(image).with(as(seller)))
                .andExpect(status().isOk());
    }

    private User loggedIn(Role role) {
        User user = new User("john", "john@example.com", "encoded");
        user.setUserId(1L);
        user.getRoles().add(role);
        when(authUtil.loggedInUser()).thenReturn(user);
        return user;
    }

    private static RequestPostProcessor as(User loggedIn) {
        return user(new CustomUserDetails(loggedIn));
    }
}
