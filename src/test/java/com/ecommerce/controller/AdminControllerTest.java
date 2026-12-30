package com.ecommerce.controller;

import com.ecommerce.dto.AnalyticsResponse;
import com.ecommerce.dto.CartResponse;
import com.ecommerce.dto.CategoryRequest;
import com.ecommerce.dto.CategoryResponse;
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
import com.ecommerce.service.AddressService;
import com.ecommerce.service.AnalyticsService;
import com.ecommerce.service.CartService;
import com.ecommerce.service.CategoryService;
import com.ecommerce.service.OrderService;
import com.ecommerce.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class})
class AdminControllerTest {

    private static final String CATEGORY_BODY = """
            {"categoryName": "Books"}""";
    private static final CategoryRequest CATEGORY_REQUEST = new CategoryRequest("Books");
    private static final CategoryResponse CATEGORY_RESPONSE = new CategoryResponse(1L, "Books");
    private static final String PRODUCT_BODY = """
            {"categoryId": 5, "productName": "Novel", "description": "A long story",
             "quantity": 3, "price": 19.99, "discount": 15}""";
    private static final ProductRequest PRODUCT_REQUEST = new ProductRequest(
            5L, "Novel", "A long story", 3, new BigDecimal("19.99"), new BigDecimal("15"));
    private static final ProductResponse PRODUCT_RESPONSE = new ProductResponse(10L, "Novel", null, "A long story", 3,
            new BigDecimal("19.99"), new BigDecimal("15"), new BigDecimal("16.99"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoryService categoryService;
    @MockitoBean
    private ProductService productService;
    @MockitoBean
    private OrderService orderService;
    @MockitoBean
    private AnalyticsService analyticsService;
    @MockitoBean
    private CartService cartService;
    @MockitoBean
    private AddressService addressService;
    @MockitoBean
    private AuthUtil authUtil;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void requestsWithoutATokenAreUnauthorized() throws Exception {
        mockMvc.perform(post("/admin/categories").contentType(MediaType.APPLICATION_JSON).content(CATEGORY_BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/admin/categories/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/admin/analytics")).andExpect(status().isUnauthorized());
        verifyNoInteractions(categoryService, analyticsService);
    }

    @Test
    void aCustomerCannotUseAdminUrls() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);

        mockMvc.perform(post("/admin/categories").with(as(customer))
                        .contentType(MediaType.APPLICATION_JSON).content(CATEGORY_BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/categories/1").with(as(customer)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/products").with(as(customer))
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/products/10").with(as(customer)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/orders").with(as(customer))).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/carts").with(as(customer))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/carts/7/items/10").with(as(customer))).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/addresses").with(as(customer))).andExpect(status().isForbidden());
        verifyNoInteractions(categoryService, productService, orderService, cartService, addressService);
    }

    @Test
    void aSellerCannotReadAnalytics() throws Exception {
        mockMvc.perform(get("/admin/analytics").with(as(loggedIn(Role.SELLER))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(analyticsService);
    }

    @Test
    void createCategoryReturnsCreated() throws Exception {
        when(categoryService.createCategory(CATEGORY_REQUEST)).thenReturn(CATEGORY_RESPONSE);

        mockMvc.perform(post("/admin/categories").with(as(loggedIn(Role.ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON).content(CATEGORY_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").value(1));
    }

    @Test
    void createCategoryRejectsAShortName() throws Exception {
        mockMvc.perform(post("/admin/categories").with(as(loggedIn(Role.ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"categoryName": "  ab    "}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.categoryName").exists());
        verifyNoInteractions(categoryService);
    }

    @Test
    void updateCategoryReturnsTheUpdatedCategory() throws Exception {
        when(categoryService.updateCategory(1L, CATEGORY_REQUEST)).thenReturn(CATEGORY_RESPONSE);

        mockMvc.perform(put("/admin/categories/1").with(as(loggedIn(Role.ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON).content(CATEGORY_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryName").value("Books"));
    }

    @Test
    void deleteCategoryReturnsTheConfirmationMessage() throws Exception {
        when(categoryService.deleteCategory(1L)).thenReturn("Category deleted");

        mockMvc.perform(delete("/admin/categories/1").with(as(loggedIn(Role.ADMIN))))
                .andExpect(status().isOk())
                .andExpect(content().string("Category deleted"));
    }

    @Test
    void anAdminCanCreateAProduct() throws Exception {
        User admin = loggedIn(Role.ADMIN);
        when(productService.createProduct(PRODUCT_REQUEST, admin)).thenReturn(PRODUCT_RESPONSE);

        mockMvc.perform(post("/admin/products").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUCT_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(10));
    }

    @Test
    void createProductRejectsADiscountOverOneHundred() throws Exception {
        mockMvc.perform(post("/admin/products").with(as(loggedIn(Role.ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PRODUCT_BODY.replace("15}", "101}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.discount").exists());
        verifyNoInteractions(productService);
    }

    @Test
    void anUnknownOrderStatusIsRejected() throws Exception {
        mockMvc.perform(put("/admin/orders/20/status").with(as(loggedIn(Role.ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status": "LOST"}"""))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(orderService);
    }

    @Test
    void anAdminGetsTheAnalytics() throws Exception {
        when(analyticsService.getAnalytics()).thenReturn(new AnalyticsResponse(3, new BigDecimal("20.50"), 2));

        mockMvc.perform(get("/admin/analytics").with(as(loggedIn(Role.ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCount").value(3))
                .andExpect(jsonPath("$.totalRevenue").value(20.50))
                .andExpect(jsonPath("$.totalOrders").value(2));
    }

    @Test
    void anAdminCanListEveryCart() throws Exception {
        when(cartService.getAllCarts()).thenReturn(List.of(new CartResponse(7L, BigDecimal.TEN, List.of())));

        mockMvc.perform(get("/admin/carts").with(as(loggedIn(Role.ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cartId").value(7));
    }

    @Test
    void anAdminCanRemoveAnItemFromAnyCart() throws Exception {
        User admin = loggedIn(Role.ADMIN);
        when(cartService.deleteProductFromCart(7L, 10L, admin)).thenReturn("Product removed");

        mockMvc.perform(delete("/admin/carts/7/items/10").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(content().string("Product removed"));
    }

    @Test
    void aBearerTokenForAnAdminCanListEveryAddress() throws Exception {
        User admin = loggedIn(Role.ADMIN);
        when(jwtService.validateAccessToken("good")).thenReturn(true);
        when(jwtService.getUsernameFromAccessToken("good")).thenReturn(admin.getEmail());
        when(customUserDetailsService.loadUserByUsername(admin.getEmail())).thenReturn(new CustomUserDetails(admin));
        when(addressService.getAddresses()).thenReturn(List.of());

        mockMvc.perform(get("/admin/addresses").header("Authorization", "Bearer good"))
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
