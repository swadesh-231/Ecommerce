package com.ecommerce.config;

import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    @Bean
    public CommandLineRunner initData(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,

            @Value("${app.admin.email}") String adminEmail,
            @Value("${app.admin.password}") String adminPassword,

            @Value("${app.delivery-partner.email}") String deliveryEmail,
            @Value("${app.delivery-partner.password}") String deliveryPassword
    ) {
        return args -> {
            createUserIfMissing(userRepository, passwordEncoder,
                    "Admin", adminEmail, adminPassword, Role.ADMIN);
            createUserIfMissing(userRepository, passwordEncoder,
                    "Delivery Partner", deliveryEmail, deliveryPassword, Role.DELIVERY_PARTNER);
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
                .name(name)
                .email(email)
                .password(passwordEncoder.encode(rawPassword))
                .role(role)
                .enabled(true)
                .build());
    }
}
