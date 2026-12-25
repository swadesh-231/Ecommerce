package com.ecommerce.security.jwt;

import com.ecommerce.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService();
    private final User user = new User("john", "john@example.com", "encoded");

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "accessSecret", "test-access-secret-key-of-at-least-32-bytes");
        ReflectionTestUtils.setField(jwtService, "accessExpiration", 60_000L);
        ReflectionTestUtils.setField(jwtService, "refreshSecret", "test-refresh-secret-key-of-at-least-32-bytes");
        ReflectionTestUtils.setField(jwtService, "refreshExpiration", 120_000L);
    }

    @Test
    void accessTokenCarriesTheEmail() {
        String token = jwtService.generateAccessToken(user);

        assertThat(jwtService.validateAccessToken(token)).isTrue();
        assertThat(jwtService.getUsernameFromAccessToken(token)).isEqualTo("john@example.com");
    }

    @Test
    void refreshTokenCarriesTheEmail() {
        String token = jwtService.generateRefreshToken(user);

        assertThat(jwtService.validateRefreshToken(token)).isTrue();
        assertThat(jwtService.getUsernameFromRefreshToken(token)).isEqualTo("john@example.com");
    }

    @Test
    void oneTokenTypeIsNotAcceptedAsTheOther() {
        assertThat(jwtService.validateRefreshToken(jwtService.generateAccessToken(user))).isFalse();
        assertThat(jwtService.validateAccessToken(jwtService.generateRefreshToken(user))).isFalse();
    }

    @Test
    void expiredTokensAreRejected() {
        ReflectionTestUtils.setField(jwtService, "accessExpiration", -1_000L);
        ReflectionTestUtils.setField(jwtService, "refreshExpiration", -1_000L);

        assertThat(jwtService.validateAccessToken(jwtService.generateAccessToken(user))).isFalse();
        assertThat(jwtService.validateRefreshToken(jwtService.generateRefreshToken(user))).isFalse();
    }

    @Test
    void malformedTokensAreRejected() {
        assertThat(jwtService.validateAccessToken("not-a-token")).isFalse();
        assertThat(jwtService.validateRefreshToken("")).isFalse();
    }
}
