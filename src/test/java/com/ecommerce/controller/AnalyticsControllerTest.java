package com.ecommerce.controller;

import com.ecommerce.dto.AnalyticsResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.security.SecurityConfig;
import com.ecommerce.security.error.AuthEntryPointJwt;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetails;
import com.ecommerce.security.user.CustomUserDetailsService;
import com.ecommerce.service.AnalyticsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AnalyticsController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class})
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnalyticsService analyticsService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void onlyAnAdminCanReadAnalytics() throws Exception {
        mockMvc.perform(get("/admin/app/analytics")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/admin/app/analytics").with(as(Role.SELLER))).andExpect(status().isForbidden());
        verifyNoInteractions(analyticsService);
    }

    @Test
    void anAdminGetsTheFigures() throws Exception {
        when(analyticsService.getAnalytics()).thenReturn(new AnalyticsResponse(3, new BigDecimal("20.50"), 2));

        mockMvc.perform(get("/admin/app/analytics").with(as(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCount").value(3))
                .andExpect(jsonPath("$.totalRevenue").value(20.50))
                .andExpect(jsonPath("$.totalOrders").value(2));
    }

    private static RequestPostProcessor as(Role role) {
        User loggedIn = new User("john", "john@example.com", "encoded");
        loggedIn.getRoles().add(role);
        return user(new CustomUserDetails(loggedIn));
    }
}
