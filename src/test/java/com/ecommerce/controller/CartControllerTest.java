package com.ecommerce.controller;

import com.ecommerce.dto.CartResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.security.SecurityConfig;
import com.ecommerce.security.error.AuthEntryPointJwt;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetails;
import com.ecommerce.security.user.CustomUserDetailsService;
import com.ecommerce.service.CartService;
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

@WebMvcTest(CartController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class})
class CartControllerTest {

    private static final CartResponse RESPONSE = new CartResponse(7L, BigDecimal.TEN, List.of());

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CartService cartService;
    @MockitoBean
    private AuthUtil authUtil;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void requestsWithoutATokenAreUnauthorized() throws Exception {
        mockMvc.perform(get("/cart")).andExpect(status().isUnauthorized());
        verifyNoInteractions(cartService);
    }

    @Test
    void addReturnsTheCart() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(cartService.addProductToCart(10L, 2, customer)).thenReturn(RESPONSE);

        mockMvc.perform(post("/cart/items").with(as(customer))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"productId": 10, "quantity": 2}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cartId").value(7));
    }

    @Test
    void aNegativeQuantityIsRejected() throws Exception {
        mockMvc.perform(post("/cart/items").with(as(loggedIn(Role.CUSTOMER)))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"productId": 10, "quantity": -2}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.quantity").exists());
        verifyNoInteractions(cartService);
    }

    @Test
    void anInvalidItemInTheListIsRejected() throws Exception {
        mockMvc.perform(put("/cart").with(as(loggedIn(Role.CUSTOMER)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"productId": 10, "quantity": 1}, {"productId": 11, "quantity": 0}]"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$['[1].quantity']").exists());
        verifyNoInteractions(cartService);
    }

    @Test
    void anUnknownOperationIsRejected() throws Exception {
        mockMvc.perform(put("/cart/items/10?operation=ad").with(as(loggedIn(Role.CUSTOMER))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(cartService);
    }

    @Test
    void aCustomerCanRemoveAnItem() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(cartService.removeProductFromOwnCart(10L, customer)).thenReturn("Product removed");

        mockMvc.perform(delete("/cart/items/10").with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(content().string("Product removed"));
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
