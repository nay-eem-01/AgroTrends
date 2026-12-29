package com.project.agriculturalblogapplication.api.config;

import com.project.agriculturalblogapplication.common.model.response.ApiError;
import com.project.agriculturalblogapplication.common.model.response.ApiResponse;
import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.UUID;

@RestControllerAdvice
@Slf4j
class ApiExceptionHandler {

    @ExceptionHandler
    ResponseEntity<ApiResponse<Void>> application(ApplicationException ex) {
        return error(ex.getHttpStatus(), ex.getMessage());
    }

    @ExceptionHandler
    ResponseEntity<ApiResponse<Void>> validation(MethodArgumentNotValidException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getBindingResult().getAllErrors().getFirst().getDefaultMessage());
    }

    @ExceptionHandler
    ResponseEntity<ApiResponse<Void>> malformed(HttpMessageNotReadableException ex) {
        return error(HttpStatus.BAD_REQUEST, ErrorCode.ERROR_INVALID_REQUEST);
    }

    @ExceptionHandler
    ResponseEntity<ApiResponse<Void>> unsupported(HttpMediaTypeNotSupportedException ex) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ErrorCode.ERROR_INVALID_REQUEST);
    }

    private ResponseEntity<ApiResponse<Void>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ApiResponse<>(status.name(), message, null, false));
    }

    @ExceptionHandler
    ResponseEntity<ApiResponse<ApiError>> unexpected(Exception ex) {
        String id = UUID.randomUUID().toString();
        log.error("Unhandled {} [errorId={}]", ex.getClass().getName(), id);
        return ResponseEntity.internalServerError().body(new ApiResponse<>("INTERNAL_SERVER_ERROR",
                "Something went wrong. Please try again later.", new ApiError(id), false));
    }
}
