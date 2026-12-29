package com.project.agriculturalblogapplication.identity.internal.model;

import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class VerifyEmailRequest {

    @NotBlank(message = ErrorCode.ERROR_TOKEN_IS_REQUIRED)
    @Size(max = 128, message = ErrorCode.ERROR_INVALID_OR_EXPIRED_LINK)
    private String token;
}
