package com.project.agriculturalblogapplication.identity.api;

public interface VerificationMail {
    void sendEmailVerification(String to, String token);
}
