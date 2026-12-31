package com.project.agriculturalblogapplication.api.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.agriculturalblogapplication.common.model.response.ApiResponse;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import com.project.agriculturalblogapplication.identity.api.MemberAuthentication;
import com.project.agriculturalblogapplication.identity.api.VerificationSms;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Configuration
@SecurityScheme(name = "jwtToken", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        var repository = new CookieCsrfTokenRepository();
        repository.setCookieName("__Host-agrotrends_csrf");
        repository.setHeaderName("X-CSRF-TOKEN");
        repository.setCookieCustomizer(cookie -> cookie.path("/").secure(true).httpOnly(true).sameSite("Strict"));
        return repository;
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:}") List<String> allowedOrigins) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Content-Type", "Accept", "Accept-Language", "Authorization", "X-CSRF-TOKEN"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/auth/**", configuration);
        source.registerCorsConfiguration("/api/user/me", configuration);
        return source;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, Optional<VerificationSms> sms,
                                            UrlBasedCorsConfigurationSource corsConfigurationSource,
                                            CsrfTokenRepository csrfTokenRepository, MemberAuthentication authentication,
                                            ObjectMapper mapper) throws Exception {
        String[] registration = {"/api/auth/sign-up", "/api/auth/verify-email", "/api/auth/resend-verification"};
        String[] phone = {"/api/auth/verify-phone", "/api/auth/resend-phone-code"};
        var paths = PathPatternRequestMatcher.withDefaults();
        var memberRoutes = new OrRequestMatcher(paths.matcher(HttpMethod.GET, "/api/user/me"),
                paths.matcher(HttpMethod.POST, "/api/auth/sign-out"));

        return http.cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .logout(AbstractHttpConfigurer::disable)
                .csrf(csrf -> {
                    csrf.csrfTokenRepository(csrfTokenRepository).ignoringRequestMatchers(registration);
                    if (sms.isPresent()) {
                        csrf.ignoringRequestMatchers(phone);
                    }
                })
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, ex) -> {
                            if (memberRoutes.matches(request)) {
                                writeError(mapper, response, HttpStatus.UNAUTHORIZED, ErrorCode.ERROR_AUTHENTICATION_REQUIRED);
                            } else {
                                writeError(mapper, response, HttpStatus.FORBIDDEN, ErrorCode.ERROR_ACCESS_DENIED);
                            }
                        })
                        .accessDeniedHandler((request, response, ex) ->
                                writeError(mapper, response, HttpStatus.FORBIDDEN, ErrorCode.ERROR_ACCESS_DENIED)))
                .addFilterBefore(new BearerMemberFilter(authentication), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(requests -> {
                    requests.requestMatchers(HttpMethod.GET, "/actuator/health/readiness", "/api/auth/csrf").permitAll();
                    requests.requestMatchers(HttpMethod.POST, registration).permitAll();
                    requests.requestMatchers(HttpMethod.POST, "/api/auth/sign-in", "/api/auth/refresh-token", "/api/auth/google").permitAll();
                    requests.requestMatchers(memberRoutes).authenticated();
                    if (sms.isPresent()) {
                        requests.requestMatchers(HttpMethod.POST, phone).permitAll();
                    }
                    requests.anyRequest().denyAll();
                })
                .build();
    }

    private void writeError(ObjectMapper mapper, HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), new ApiResponse<>(status.name(), message, null, false));
    }
}
