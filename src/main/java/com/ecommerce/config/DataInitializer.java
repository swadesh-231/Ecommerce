package com.ecommerce.config;

import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.Set;

@Configuration
public class DataInitializer {

    @Bean
    public CommandLineRunner initData(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,

            @Value("${app.admin.email}") String adminEmail,
            @Value("${app.admin.password}") String adminPassword,

            @Value("${app.seller.email}") String sellerEmail,
            @Value("${app.seller.password}") String sellerPassword,

            @Value("${app.delivery-partner.email}") String deliveryEmail,
            @Value("${app.delivery-partner.password}") String deliveryPassword
    ) {
        return args -> {
            createUserIfMissing(userRepository, passwordEncoder,
                    "admin", adminEmail, adminPassword, Role.ADMIN);
            createUserIfMissing(userRepository, passwordEncoder,
                    "seller", sellerEmail, sellerPassword, Role.SELLER);
            createUserIfMissing(userRepository, passwordEncoder,
                    "delivery_partner", deliveryEmail, deliveryPassword, Role.DELIVERY_PARTNER);
        };
    }

    private void createUserIfMissing(UserRepository userRepository,
                                     PasswordEncoder passwordEncoder,
                                     String name, String rawEmail, String rawPassword, Role role) {
        String email = rawEmail.trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            return;
        }
        userRepository.save(User.builder()
                .userName(name)
                .email(email)
                .password(passwordEncoder.encode(rawPassword))
                .roles(new HashSet<>(Set.of(role)))
                .enabled(true)
                .build());
    }
}
