package com.ecommerce.controller;

import com.ecommerce.dto.OrderRequest;
import com.ecommerce.dto.OrderResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.entity.enums.PaymentMode;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.security.SecurityConfig;
import com.ecommerce.security.error.AuthEntryPointJwt;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetails;
import com.ecommerce.security.user.CustomUserDetailsService;
import com.ecommerce.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class})
class OrderControllerTest {

    private static final String BODY = """
            {"addressId": 4, "paymentMethod": "CASH_ON_DELIVERY"}""";
    private static final OrderResponse RESPONSE = new OrderResponse(20L, "john@example.com", List.of(),
            LocalDate.of(2026, 1, 1), null, BigDecimal.TEN, OrderStatus.ACCEPTED, 4L);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;
    @MockitoBean
    private AuthUtil authUtil;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void requestsWithoutATokenAreUnauthorized() throws Exception {
        mockMvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(orderService);
    }

    @Test
    void aCustomerCanPlaceAnOrder() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(orderService.placeOrder(new OrderRequest(4L, PaymentMode.CASH_ON_DELIVERY), customer))
                .thenReturn(RESPONSE);

        mockMvc.perform(post("/orders").with(as(customer))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderStatus").value("ACCEPTED"));
    }

    @Test
    void aCustomerCannotUseAdminOrSellerOrderUrls() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);

        mockMvc.perform(get("/admin/orders").with(as(customer))).andExpect(status().isForbidden());
        mockMvc.perform(get("/seller/orders").with(as(customer))).andExpect(status().isForbidden());
        mockMvc.perform(put("/seller/orders/20/status").with(as(customer))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status": "DELIVERED"}"""))
                .andExpect(status().isForbidden());
        verifyNoInteractions(orderService);
    }

    @Test
    void anUnknownStatusIsRejected() throws Exception {
        mockMvc.perform(put("/admin/orders/20/status").with(as(loggedIn(Role.ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status": "LOST"}"""))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(orderService);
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
