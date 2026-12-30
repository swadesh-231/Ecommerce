package com.ecommerce.controller;

import com.ecommerce.dto.AddressRequest;
import com.ecommerce.dto.AddressResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.ResourceInUseException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.security.SecurityConfig;
import com.ecommerce.security.error.AuthEntryPointJwt;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetails;
import com.ecommerce.security.user.CustomUserDetailsService;
import com.ecommerce.service.AddressService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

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

@WebMvcTest(AddressController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class})
class AddressControllerTest {

    private static final String BODY = """
            {"street": "Main Street", "buildingName": "Tower One", "city": "Kolkata",
             "state": "West Bengal", "country": "India", "pincode": "700001"}""";
    private static final AddressRequest REQUEST =
            new AddressRequest("Main Street", "Tower One", "Kolkata", "West Bengal", "India", "700001", null, null);
    private static final AddressResponse RESPONSE =
            new AddressResponse(10L, "Main Street", "Tower One", "Kolkata", "West Bengal", "India", "700001", null, null);

    @Autowired
    private MockMvc mockMvc;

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
        mockMvc.perform(get("/addresses")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/addresses/10")).andExpect(status().isUnauthorized());
        verifyNoInteractions(addressService);
    }

    @Test
    void createReturnsCreated() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(addressService.createAddress(REQUEST, customer)).thenReturn(RESPONSE);

        mockMvc.perform(post("/addresses").with(as(customer))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.addressId").value(10));
    }

    @Test
    void createRejectsInvalidFields() throws Exception {
        mockMvc.perform(post("/addresses").with(as(loggedIn(Role.CUSTOMER)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"street": "abc", "buildingName": "", "city": "ab",
                                 "state": "a", "country": "a", "pincode": "12345678901"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.street").exists())
                .andExpect(jsonPath("$.buildingName").exists())
                .andExpect(jsonPath("$.city").exists())
                .andExpect(jsonPath("$.state").exists())
                .andExpect(jsonPath("$.country").exists())
                .andExpect(jsonPath("$.pincode").exists());
        verifyNoInteractions(addressService);
    }

    @Test
    void createRejectsCoordinatesThatAreOutOfRangeOrIncomplete() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        for (String coordinates : List.of(
                "\"latitude\": 91, \"longitude\": 0",
                "\"latitude\": 0, \"longitude\": -181",
                "\"latitude\": 22.5726",
                "\"longitude\": 88.3639",
                "\"latitude\": \"NaN\", \"longitude\": \"NaN\"",
                "\"latitude\": \"Infinity\", \"longitude\": 0")) {
            mockMvc.perform(post("/addresses").with(as(customer))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(BODY.replace("}", ", " + coordinates + "}")))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(addressService);
    }

    @Test
    void updateRejectsInvalidFields() throws Exception {
        mockMvc.perform(put("/addresses/10").with(as(loggedIn(Role.CUSTOMER)))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(addressService);
    }

    @Test
    void listingReturnsOnlyTheLoggedInUsersAddresses() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(addressService.getUserAddresses(customer)).thenReturn(List.of(RESPONSE));

        mockMvc.perform(get("/addresses").with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].city").value("Kolkata"));
    }

    @Test
    void getByIdReturnsTheAddress() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(addressService.getAddressById(10L, customer)).thenReturn(RESPONSE);

        mockMvc.perform(get("/addresses/10").with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.street").value("Main Street"));
    }

    @Test
    void getByIdReturnsNotFound() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(addressService.getAddressById(99L, customer))
                .thenThrow(new ResourceNotFoundException("Address", "addressId", 99L));

        mockMvc.perform(get("/addresses/99").with(as(customer)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.message").value("Address not found with addressId: 99"));
    }

    @Test
    void getByIdReturnsForbiddenForSomeoneElsesAddress() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(addressService.getAddressById(10L, customer))
                .thenThrow(new UnauthorizedActionException("view", "address", 10L));

        mockMvc.perform(get("/addresses/10").with(as(customer)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.message").value("You are not allowed to view address with id: 10"));
    }

    @Test
    void updateReturnsTheUpdatedAddress() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(addressService.updateAddress(10L, REQUEST, customer)).thenReturn(RESPONSE);

        mockMvc.perform(put("/addresses/10").with(as(customer))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.addressId").value(10));
    }

    @Test
    void deleteReturnsTheConfirmationMessage() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(addressService.deleteAddress(10L, customer)).thenReturn("Address deleted");

        mockMvc.perform(delete("/addresses/10").with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(content().string("Address deleted"));
    }

    // The tests below send a real Authorization header, so they go through JwtAuthFilter.

    @Test
    void deleteReturnsConflictForAnAddressUsedByAnOrder() throws Exception {
        User customer = loggedIn(Role.CUSTOMER);
        when(addressService.deleteAddress(10L, customer))
                .thenThrow(new ResourceInUseException("Address", "addressId", 10L, "an order"));

        mockMvc.perform(delete("/addresses/10").with(as(customer)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.message")
                        .value("Address with addressId: 10 is used by an order and cannot be deleted"));
    }

    @Test
    void anInvalidBearerTokenIsUnauthorized() throws Exception {
        when(jwtService.validateAccessToken("bad")).thenReturn(false);

        mockMvc.perform(get("/addresses").header("Authorization", "Bearer bad"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or expired token"));
        verifyNoInteractions(addressService);
    }

    @Test
    void aTokenForADisabledAccountIsUnauthorized() throws Exception {
        User disabled = loggedIn(Role.CUSTOMER);
        disabled.setEnabled(false);
        when(jwtService.validateAccessToken("good")).thenReturn(true);
        when(jwtService.getUsernameFromAccessToken("good")).thenReturn(disabled.getEmail());
        when(customUserDetailsService.loadUserByUsername(disabled.getEmail()))
                .thenReturn(new CustomUserDetails(disabled));

        mockMvc.perform(get("/addresses").header("Authorization", "Bearer good"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(addressService);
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
