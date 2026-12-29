package com.project.agriculturalblogapplication.identity.api;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ApplicationException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final String lang;

    public ApplicationException(HttpStatus httpStatus, String message, String lang) {
        super(message);
        this.httpStatus = httpStatus;
        this.lang = lang;
    }
}
