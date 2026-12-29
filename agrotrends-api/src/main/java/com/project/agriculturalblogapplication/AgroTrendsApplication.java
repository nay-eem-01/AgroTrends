package com.project.agriculturalblogapplication;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class AgroTrendsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgroTrendsApplication.class, args);
    }
}
