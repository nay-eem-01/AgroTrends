package com.project.agriculturalblogapplication.api.config;

import com.project.agriculturalblogapplication.identity.api.VerificationSms;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;
import java.util.Optional;

@Configuration
class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:}") List<String> allowedOrigins) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("POST", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Content-Type", "Accept", "Accept-Language", "Authorization"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/auth/**", configuration);
        return source;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, Optional<VerificationSms> sms,
                                            UrlBasedCorsConfigurationSource corsConfigurationSource) throws Exception {
        String[] registration = {"/api/auth/sign-up", "/api/auth/verify-email", "/api/auth/resend-verification"};
        String[] phone = {"/api/auth/verify-phone", "/api/auth/resend-phone-code"};
        return http.cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> {
                    csrf.ignoringRequestMatchers(registration);
                    if (sms.isPresent()) {
                        csrf.ignoringRequestMatchers(phone);
                    }
                })
                .authorizeHttpRequests(requests -> {
                    requests.requestMatchers(HttpMethod.GET, "/actuator/health/readiness").permitAll();
                    requests.requestMatchers(HttpMethod.POST, registration).permitAll();
                    if (sms.isPresent()) {
                        requests.requestMatchers(HttpMethod.POST, phone).permitAll();
                    }
                    requests.anyRequest().denyAll();
                })
                .build();
    }
}
