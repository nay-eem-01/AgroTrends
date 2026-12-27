package com.project.agriculturalblogapplication.common.model.response;

public record ApiResponse<T>(String status, String message, T payload, boolean success) {
}
