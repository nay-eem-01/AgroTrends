package com.project.agriculturalblogapplication.identity.api;

public interface VerificationSms {
    void sendCode(String phone, String code);
}
