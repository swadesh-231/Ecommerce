package com.ecommerce.controller;

import com.ecommerce.dto.AuthTokens;
import com.ecommerce.dto.LoginRequest;
import com.ecommerce.dto.UserRequest;
import com.ecommerce.dto.UserResponse;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.InvalidTokenException;
import com.ecommerce.exception.ResourceAlreadyExistsException;
import com.ecommerce.security.SecurityConfig;
import com.ecommerce.security.cookie.RefreshTokenCookieService;
import com.ecommerce.security.error.AuthEntryPointJwt;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.service.AuthService;
import com.ecommerce.security.user.CustomUserDetailsService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, AuthEntryPointJwt.class, RefreshTokenCookieService.class})
class AuthControllerTest {

    private static final String REGISTER_BODY = """
            {"userName": "john", "email": "john@example.com", "password": "password123"}""";
    private static final String LOGIN_BODY = """
            {"email": "john@example.com", "password": "password123"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void registerReturnsCreatedWithoutAToken() throws Exception {
        when(authService.registerUser(new UserRequest("john", "john@example.com", "password123")))
                .thenReturn(new UserResponse(1L, "john", "john@example.com", Set.of(Role.CUSTOMER), List.of(), null));

        mockMvc.perform(json("/auth/register", REGISTER_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(cookie().doesNotExist("refreshToken"));
    }

    @Test
    void registerRejectsInvalidFields() throws Exception {
        mockMvc.perform(json("/auth/register", """
                        {"userName": " ", "email": "not-an-email", "password": "short"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.userName").exists())
                .andExpect(jsonPath("$.email").exists())
                .andExpect(jsonPath("$.password").exists());
        verifyNoInteractions(authService);
    }

    @Test
    void registerRejectsAPasswordOver72Bytes() throws Exception {
        // 37 two-byte characters are within any character limit but 74 bytes, more than BCrypt reads
        mockMvc.perform(json("/auth/register", """
                        {"userName": "john", "email": "john@example.com", "password": "%s"}"""
                        .formatted("é".repeat(37))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.password").value("must be at most 72 bytes long"));
        verifyNoInteractions(authService);
    }

    @Test
    void registerReturnsConflictForATakenEmail() throws Exception {
        when(authService.registerUser(any()))
                .thenThrow(new ResourceAlreadyExistsException("User", "email", "john@example.com"));

        mockMvc.perform(json("/auth/register", REGISTER_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.message").value("User already exists with email: john@example.com"));
    }

    @Test
    void loginReturnsTheAccessTokenAndSetsTheRefreshCookie() throws Exception {
        when(authService.login(new LoginRequest("john@example.com", "password123")))
                .thenReturn(new AuthTokens("access", "refresh"));

        mockMvc.perform(json("/auth/login", LOGIN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(cookie().value("refreshToken", "refresh"))
                .andExpect(cookie().httpOnly("refreshToken", true))
                .andExpect(cookie().secure("refreshToken", true))
                .andExpect(cookie().attribute("refreshToken", "SameSite", "Strict"))
                .andExpect(cookie().path("refreshToken", "/api/v1/auth"))
                .andExpect(cookie().maxAge("refreshToken", 120))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
    }

    @Test
    void loginReturnsUnauthorizedForBadCredentials() throws Exception {
        when(authService.login(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(json("/auth/login", LOGIN_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Bad credentials"))
                .andExpect(cookie().doesNotExist("refreshToken"));
    }

    @Test
    void loginRejectsMissingFields() throws Exception {
        mockMvc.perform(json("/auth/login", "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.email").exists())
                .andExpect(jsonPath("$.password").exists());
        verifyNoInteractions(authService);
    }

    @Test
    void loginRejectsMalformedJson() throws Exception {
        mockMvc.perform(json("/auth/login", "{"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(authService);
    }

    @Test
    void aStaleAccessTokenDoesNotBlockLogin() throws Exception {
        when(authService.login(any())).thenReturn(new AuthTokens("access", "refresh"));

        mockMvc.perform(json("/auth/login", LOGIN_BODY)
                        .servletPath("/auth/login")
                        .header("Authorization", "Bearer stale"))
                .andExpect(status().isOk());
        verifyNoInteractions(jwtService);
    }

    @Test
    void refreshReturnsANewAccessTokenAndLeavesTheCookieAlone() throws Exception {
        when(authService.refreshToken("refresh")).thenReturn(new AuthTokens("new-access", "refresh"));

        mockMvc.perform(post("/auth/refresh").cookie(new Cookie("refreshToken", "refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    void refreshReturnsUnauthorizedForAnInvalidCookie() throws Exception {
        when(authService.refreshToken("bad"))
                .thenThrow(new InvalidTokenException("refresh", "it is invalid or expired"));

        mockMvc.perform(post("/auth/refresh").cookie(new Cookie("refreshToken", "bad")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.message").value("Invalid refresh token: it is invalid or expired"));
    }

    @Test
    void refreshReturnsUnauthorizedWithoutACookieAndIgnoresATokenInTheBody() throws Exception {
        when(authService.refreshToken(null))
                .thenThrow(new InvalidTokenException("refresh", "it is invalid or expired"));

        mockMvc.perform(json("/auth/refresh", """
                        {"refreshToken": "refresh"}"""))
                .andExpect(status().isUnauthorized());
        verify(authService).refreshToken(null);
    }

    @Test
    void refreshIsRefusedForAForeignOrigin() throws Exception {
        mockMvc.perform(post("/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                        .cookie(new Cookie("refreshToken", "refresh")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(authService);
    }

    @Test
    void logoutClearsTheRefreshCookie() throws Exception {
        mockMvc.perform(post("/auth/logout").cookie(new Cookie("refreshToken", "refresh")))
                .andExpect(status().isNoContent())
                .andExpect(cookie().value("refreshToken", ""))
                .andExpect(cookie().maxAge("refreshToken", 0))
                .andExpect(cookie().httpOnly("refreshToken", true))
                .andExpect(cookie().secure("refreshToken", true))
                .andExpect(cookie().attribute("refreshToken", "SameSite", "Strict"))
                .andExpect(cookie().path("refreshToken", "/api/v1/auth"));
        verifyNoInteractions(authService);
    }

    @Test
    void logoutSucceedsWithoutACookie() throws Exception {
        mockMvc.perform(post("/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("refreshToken", 0));
    }

    @Test
    void aStaleAccessTokenDoesNotBlockLogout() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .servletPath("/auth/logout")
                        .header("Authorization", "Bearer stale"))
                .andExpect(status().isNoContent());
        verifyNoInteractions(jwtService);
    }

    private static MockHttpServletRequestBuilder json(String url, String body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
