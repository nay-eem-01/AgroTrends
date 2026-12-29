package com.project.agriculturalblogapplication.identity.internal.model;

import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class VerifyPhoneRequest {

    @Schema(description = "Country code; +880 when left out", example = "+880")
    @Size(max = 5, message = ErrorCode.ERROR_INVALID_REQUEST)
    private String countryCode;

    @Schema(example = "1712345678")
    @NotBlank(message = ErrorCode.ERROR_MOBILE_NUMBER_IS_REQUIRED)
    @Size(max = 32, message = ErrorCode.ERROR_INVALID_REQUEST)
    private String mobileNumber;

    @NotBlank(message = ErrorCode.ERROR_CODE_IS_REQUIRED)
    @Pattern(regexp = "\\d{6}", message = ErrorCode.ERROR_INVALID_OR_EXPIRED_CODE)
    @Size(max = 6, message = ErrorCode.ERROR_INVALID_REQUEST)
    private String code;
}
