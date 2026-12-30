package com.ecommerce.security.cookie;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class RefreshTokenCookieServiceTest {

    private final RefreshTokenCookieService cookieService =
            new RefreshTokenCookieService("/api/v1", 604_800_000L, true, "Strict");

    @Test
    void createsALockedDownCookieThatLivesAsLongAsTheToken() {
        ResponseCookie cookie = cookieService.create("token");

        assertThat(cookie.getName()).isEqualTo("refreshToken");
        assertThat(cookie.getValue()).isEqualTo("token");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Strict");
        assertThat(cookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(cookie.getMaxAge()).isEqualTo(Duration.ofDays(7));
        assertThat(cookie.getDomain()).isNull();
    }

    @Test
    void clearsWithTheSameNamePathAndFlags() {
        ResponseCookie cookie = cookieService.clear();

        assertThat(cookie.getName()).isEqualTo("refreshToken");
        assertThat(cookie.getValue()).isEmpty();
        assertThat(cookie.getMaxAge()).isEqualTo(Duration.ZERO);
        assertThat(cookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Strict");
    }

    @Test
    void followsTheConfiguredSecureFlagSameSiteAndContextPath() {
        ResponseCookie cookie = new RefreshTokenCookieService("", 60_000L, false, "Lax").create("token");

        assertThat(cookie.isSecure()).isFalse();
        assertThat(cookie.getSameSite()).isEqualTo("Lax");
        assertThat(cookie.getPath()).isEqualTo("/auth");
    }
}
