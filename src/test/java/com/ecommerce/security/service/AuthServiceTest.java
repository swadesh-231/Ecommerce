package com.ecommerce.security.service;

import com.ecommerce.dto.AuthTokens;
import com.ecommerce.dto.LoginRequest;
import com.ecommerce.dto.UserRequest;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.InvalidTokenException;
import com.ecommerce.exception.ResourceAlreadyExistsException;
import com.ecommerce.mapper.UserMapper;
import com.ecommerce.repository.UserRepository;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetails;
import com.ecommerce.security.user.CustomUserDetailsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;
    @Mock
    private CustomUserDetailsService customUserDetailsService;

    @InjectMocks
    private AuthServiceImpl authService;

    private final UserRequest request = new UserRequest("  john  ", " John@Example.COM ", "password123");

    @Test
    void registerSavesANormalizedCustomerWithAnEncodedPassword() {
        when(passwordEncoder.encode("password123")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        authService.registerUser(request);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        User user = saved.getValue();
        assertThat(user.getUserName()).isEqualTo("john");
        assertThat(user.getEmail()).isEqualTo("john@example.com");
        assertThat(user.getPassword()).isEqualTo("encoded");
        assertThat(user.getRoles()).containsExactly(Role.CUSTOMER);
        assertThat(user.isEnabled()).isTrue();
        verify(userMapper).toResponse(user);
    }

    @Test
    void registerRejectsATakenEmail() {
        when(userRepository.existsByEmail("john@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerUser(request))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessage("User already exists with email: john@example.com");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerRejectsATakenUserName() {
        when(userRepository.existsByUserName("john")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerUser(request))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessage("User already exists with userName: john");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginAuthenticatesWithTheNormalizedEmailAndReturnsBothTokens() {
        User user = new User("john", "john@example.com", "encoded");
        CustomUserDetails principal = new CustomUserDetails(user);
        ArgumentCaptor<UsernamePasswordAuthenticationToken> token =
                ArgumentCaptor.forClass(UsernamePasswordAuthenticationToken.class);
        when(authenticationManager.authenticate(token.capture()))
                .thenReturn(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        when(jwtService.generateAccessToken(user)).thenReturn("access");
        when(jwtService.generateRefreshToken(user)).thenReturn("refresh");

        AuthTokens tokens = authService.login(new LoginRequest(" John@Example.COM ", "password123"));

        assertThat(tokens).isEqualTo(new AuthTokens("access", "refresh"));
        assertThat(token.getValue().getPrincipal()).isEqualTo("john@example.com");
        assertThat(token.getValue().getCredentials()).isEqualTo("password123");
    }

    @Test
    void loginIssuesNoTokensForBadCredentials() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("john@example.com", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(jwtService);
    }

    @Test
    void refreshReturnsANewAccessTokenAndTheSameRefreshToken() {
        User user = new User("john", "john@example.com", "encoded");
        when(jwtService.validateRefreshToken("refresh")).thenReturn(true);
        when(jwtService.getUsernameFromRefreshToken("refresh")).thenReturn("john@example.com");
        when(customUserDetailsService.loadUserByUsername("john@example.com")).thenReturn(new CustomUserDetails(user));
        when(jwtService.generateAccessToken(user)).thenReturn("new-access");

        assertThat(authService.refreshToken("refresh")).isEqualTo(new AuthTokens("new-access", "refresh"));
        verify(jwtService, never()).generateRefreshToken(any());
    }

    @Test
    void refreshRejectsAnInvalidToken() {
        when(jwtService.validateRefreshToken("bad")).thenReturn(false);

        assertThatThrownBy(() -> authService.refreshToken("bad"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Invalid refresh token: it is invalid or expired");
        verifyNoInteractions(customUserDetailsService);
    }

    @Test
    void refreshRejectsADisabledAccount() {
        User user = new User("john", "john@example.com", "encoded");
        user.setEnabled(false);
        when(jwtService.validateRefreshToken("refresh")).thenReturn(true);
        when(jwtService.getUsernameFromRefreshToken("refresh")).thenReturn("john@example.com");
        when(customUserDetailsService.loadUserByUsername("john@example.com")).thenReturn(new CustomUserDetails(user));

        assertThatThrownBy(() -> authService.refreshToken("refresh"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Invalid refresh token: the account is disabled");
        verify(jwtService, never()).generateAccessToken(any());
    }

    @Test
    void refreshRejectsAMissingToken() {
        assertThatThrownBy(() -> authService.refreshToken(null))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Invalid refresh token: it is invalid or expired");
        verifyNoInteractions(customUserDetailsService);
    }

    @Test
    void refreshRejectsADeletedAccountWithoutNamingIt() {
        when(jwtService.validateRefreshToken("refresh")).thenReturn(true);
        when(jwtService.getUsernameFromRefreshToken("refresh")).thenReturn("john@example.com");
        when(customUserDetailsService.loadUserByUsername("john@example.com"))
                .thenThrow(new UsernameNotFoundException("User not found with email: john@example.com"));

        assertThatThrownBy(() -> authService.refreshToken("refresh"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Invalid refresh token: it is invalid or expired");
        verify(jwtService, never()).generateAccessToken(any());
    }
}
