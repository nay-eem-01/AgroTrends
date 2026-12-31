package com.project.agriculturalblogapplication.api;

import com.project.agriculturalblogapplication.common.model.response.ApiError;
import com.project.agriculturalblogapplication.common.model.response.ApiResponse;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FoundationHttpTest extends PostgresHttpTest {

    @Test
    void exposesReadinessWithoutHealthDetails() throws Exception {
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void deniesOtherRoutes() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isForbidden());
        mvc.perform(get("/api/user/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void preservesTheErrorEnvelope() throws Exception {
        var response = new ApiResponse<>("INTERNAL_SERVER_ERROR", "Something went wrong.",
                new ApiError("example-error"), false);

        assertThat(mapper.readTree(mapper.writeValueAsString(response))).isEqualTo(mapper.readTree("""
                {"status":"INTERNAL_SERVER_ERROR","message":"Something went wrong.",
                 "payload":{"errorId":"example-error"},"success":false}
                """));
    }

    @Test
    void requiresEmailAndBlocksSmsWhenThereIsNoSmsProvider() throws Exception {
        submit("sign-up", Map.of("name", "Sam", "mobileNumber", "01712345678", "password", password()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Email is required."));
        submit("verify-phone", Map.of()).andExpect(status().isForbidden());
        submit("resend-phone-code", Map.of()).andExpect(status().isForbidden());
        submit("sign-in", Map.of()).andExpect(status().isForbidden());
    }

    @Test
    void missingMailConfigurationDoesNotCreateAnUnreachableAccount() throws Exception {
        submit("sign-up", Map.of("name", "Sam", "email", "sam@example.org", "password", password()))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.success").value(false));
        assertThat(database.queryForObject("select count(*) from identity_account", Integer.class)).isZero();
    }
}
