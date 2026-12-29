package com.project.agriculturalblogapplication.api.config;

import com.project.agriculturalblogapplication.identity.api.VerificationMail;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration
@ConditionalOnProperty("spring.mail.host")
class VerificationMailConfig {

    @Bean
    VerificationMail verificationMail(JavaMailSender sender, @Value("${app.mail.from}") String from,
                                      @Value("${app.frontend-url}") String frontendUrl) {
        return (to, token) -> {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject("Confirm your AgroTrends e-mail");
            message.setText("Welcome to AgroTrends!\n\nOpen this link within 24 hours to confirm your e-mail address:\n"
                    + frontendUrl + "/verify-email?token=" + token
                    + "\n\nIf you did not create an account, you can ignore this e-mail.");
            sender.send(message);
        };
    }
}
