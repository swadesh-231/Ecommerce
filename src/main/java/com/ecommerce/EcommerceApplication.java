package com.ecommerce;

import com.ecommerce.config.EnvConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class EcommerceApplication {

    public static void main(String[] args) {
        EnvConfig.load();
        SpringApplication.run(EcommerceApplication.class, args);
    }

}
