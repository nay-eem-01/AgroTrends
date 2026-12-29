package com.project.agriculturalblogapplication.identity.internal.model;

import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SignUpRequest {

    @NotBlank(message = ErrorCode.ERROR_FIRST_NAME_IS_REQUIRED)
    @Size(max = 120, message = ErrorCode.ERROR_INVALID_REQUEST)
    private String name;

    @Schema(description = "Required for email registration", example = "rahim@example.com")
    @Size(max = 254, message = ErrorCode.ERROR_INVALID_REQUEST)
    private String email;

    @Schema(description = "Country code; +880 when left out", example = "+880")
    @Size(max = 5, message = ErrorCode.ERROR_INVALID_REQUEST)
    private String countryCode;

    @Schema(description = "Optional when an e-mail is given", example = "1712345678")
    @Size(max = 32, message = ErrorCode.ERROR_INVALID_REQUEST)
    private String mobileNumber;

    @NotBlank(message = ErrorCode.ERROR_PASSWORD_IS_REQUIRED)
    @Size(max = 128, message = ErrorCode.ERROR_INVALID_REQUEST)
    private String password;
}
