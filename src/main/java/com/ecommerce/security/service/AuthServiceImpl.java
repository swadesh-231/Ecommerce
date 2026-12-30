package com.ecommerce.security.service;

import com.ecommerce.dto.AuthTokens;
import com.ecommerce.dto.LoginRequest;
import com.ecommerce.dto.UserRequest;
import com.ecommerce.dto.UserResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.InvalidTokenException;
import com.ecommerce.exception.ResourceAlreadyExistsException;
import com.ecommerce.mapper.UserMapper;
import com.ecommerce.repository.UserRepository;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetails;
import com.ecommerce.security.user.CustomUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final CustomUserDetailsService customUserDetailsService;

    @Override
    @Transactional
    public UserResponse registerUser(UserRequest request) {
        String email = normalizeEmail(request.email());
        String userName = request.userName().trim();
        if (userRepository.existsByEmail(email)) {
            throw new ResourceAlreadyExistsException("User", "email", email);
        }
        if (userRepository.existsByUserName(userName)) {
            throw new ResourceAlreadyExistsException("User", "userName", userName);
        }
        User user = new User(userName, email, passwordEncoder.encode(request.password()));
        user.getRoles().add(Role.CUSTOMER);
        return userMapper.toResponse(userRepository.save(user));
    }

    @Override
    public AuthTokens login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizeEmail(request.email()), request.password()));
        User user = ((CustomUserDetails) authentication.getPrincipal()).user();
        return new AuthTokens(jwtService.generateAccessToken(user), jwtService.generateRefreshToken(user));
    }

    @Override
    public AuthTokens refreshToken(String refreshToken) {
        if (!jwtService.validateRefreshToken(refreshToken)) {
            throw invalidRefreshToken();
        }
        CustomUserDetails userDetails = loadTokenOwner(jwtService.getUsernameFromRefreshToken(refreshToken));
        if (!userDetails.isEnabled()) {
            throw new InvalidTokenException("refresh", "the account is disabled");
        }
        return new AuthTokens(jwtService.generateAccessToken(userDetails.user()), refreshToken);
    }

    private CustomUserDetails loadTokenOwner(String email) {
        try {
            return (CustomUserDetails) customUserDetailsService.loadUserByUsername(email);
        } catch (UsernameNotFoundException ex) {
            throw invalidRefreshToken();
        }
    }

    private InvalidTokenException invalidRefreshToken() {
        return new InvalidTokenException("refresh", "it is invalid or expired");
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
