package com.ecommerce.controller;

import com.ecommerce.dto.DeliveryResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.DeliveryStatus;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.DeliveryNotAvailableException;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.security.SecurityConfig;
import com.ecommerce.security.error.AuthEntryPointJwt;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetails;
import com.ecommerce.security.user.CustomUserDetailsService;
import com.ecommerce.service.DeliveryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DeliveryPartnerController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class})
class DeliveryPartnerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DeliveryService deliveryService;
    @MockitoBean
    private AuthUtil authUtil;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void requestsWithoutATokenAreUnauthorized() throws Exception {
        mockMvc.perform(get("/delivery-partner/deliveries/available")).andExpect(status().isUnauthorized());
        verifyNoInteractions(deliveryService);
    }

    @Test
    void otherRolesAreForbidden() throws Exception {
        for (Role role : new Role[]{Role.CUSTOMER, Role.SELLER, Role.ADMIN}) {
            mockMvc.perform(post("/delivery-partner/deliveries/5/accept").with(as(loggedIn(role))))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(deliveryService);
    }

    @Test
    void aPartnerCanAcceptADelivery() throws Exception {
        User partner = loggedIn(Role.DELIVERY_PARTNER);
        when(deliveryService.accept(5L, partner)).thenReturn(new DeliveryResponse(
                5L, 20L, DeliveryStatus.ACCEPTED, Instant.EPOCH, Instant.EPOCH, null));

        mockMvc.perform(post("/delivery-partner/deliveries/5/accept").with(as(partner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void aTakenDeliveryIsAConflict() throws Exception {
        User partner = loggedIn(Role.DELIVERY_PARTNER);
        when(deliveryService.accept(5L, partner)).thenThrow(new DeliveryNotAvailableException(5L));

        mockMvc.perform(post("/delivery-partner/deliveries/5/accept").with(as(partner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.message").value("Delivery 5 is no longer available"));
    }

    @Test
    void aStatusIsRequired() throws Exception {
        mockMvc.perform(put("/delivery-partner/deliveries/5/status").with(as(loggedIn(Role.DELIVERY_PARTNER)))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").exists());
        verifyNoInteractions(deliveryService);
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
