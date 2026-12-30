package com.ecommerce.security.websocket;

import com.ecommerce.constants.AppConstants;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.security.jwt.JwtService;
import com.ecommerce.security.user.CustomUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Collection;

@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {
    private static final String BEARER = "Bearer ";
    private static final String PARTNER_AUTHORITY = "ROLE_" + Role.DELIVERY_PARTNER.name();

    private final JwtService jwtService;
    private final CustomUserDetailsService customUserDetailsService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        switch (accessor.getCommand()) {
            case CONNECT, STOMP ->
                    accessor.setUser(authenticate(message, accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION)));
            case SUBSCRIBE -> requireAllowedSubscription(message, accessor);
            case UNSUBSCRIBE, DISCONNECT -> {
            }
            default -> throw new MessageDeliveryException(message, "Only subscribing is allowed");
        }
        return message;
    }

    private void requireAllowedSubscription(Message<?> message, StompHeaderAccessor accessor) {
        if (!AppConstants.DELIVERY_TOPIC.equals(accessor.getDestination()) || !isPartner(accessor.getUser())) {
            throw new MessageDeliveryException(message, "Subscription is not allowed");
        }
    }

    private Authentication authenticate(Message<?> message, String header) {
        if (header == null || !header.startsWith(BEARER)) {
            throw new MessageDeliveryException(message, "An access token is required");
        }
        String token = header.substring(BEARER.length());
        if (!jwtService.validateAccessToken(token)) {
            throw new MessageDeliveryException(message, "Invalid or expired token");
        }
        UserDetails user = customUserDetailsService.loadUserByUsername(jwtService.getUsernameFromAccessToken(token));
        if (!user.isEnabled() || !hasPartnerRole(user.getAuthorities())) {
            throw new MessageDeliveryException(message, "Only delivery partners can connect");
        }
        return new UsernamePasswordAuthenticationToken(user.getUsername(), null, user.getAuthorities());
    }

    private boolean isPartner(Principal principal) {
        return principal instanceof Authentication authentication
                && hasPartnerRole(authentication.getAuthorities());
    }

    private boolean hasPartnerRole(Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream().anyMatch(authority -> PARTNER_AUTHORITY.equals(authority.getAuthority()));
    }
}
