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
public class EmailRequest {

    @NotBlank(message = ErrorCode.ERROR_EMAIL_IS_REQUIRED)
    @Size(max = 254, message = ErrorCode.ERROR_INVALID_REQUEST)
    private String email;
}
