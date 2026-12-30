package com.ecommerce.security.cookie;

import com.ecommerce.constants.AppConstants;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RefreshTokenCookieService {
    private final String path;
    private final Duration lifetime;
    private final boolean secure;
    private final String sameSite;

    public RefreshTokenCookieService(@Value("${server.servlet.context-path:}") String contextPath,
                                     @Value("${app.jwt.refresh-token.expiration}") long expirationMillis,
                                     @Value("${app.cookie.secure:true}") boolean secure,
                                     @Value("${app.cookie.same-site:Strict}") String sameSite) {
        this.path = contextPath + "/auth";
        this.lifetime = Duration.ofMillis(expirationMillis);
        this.secure = secure;
        this.sameSite = sameSite;
    }

    public ResponseCookie create(String refreshToken) {
        return build(refreshToken, lifetime);
    }

    public ResponseCookie clear() {
        return build("", Duration.ZERO);
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(AppConstants.REFRESH_TOKEN_COOKIE, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
