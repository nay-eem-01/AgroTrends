package com.project.agriculturalblogapplication.api;

import com.project.agriculturalblogapplication.common.model.response.ApiError;
import com.project.agriculturalblogapplication.common.model.response.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
    void phoneSignInStaysDisabledWithoutSms(@Autowired PasswordEncoder encoder) throws Exception {
        String phone = "+8801712345499";
        String password = password();
        database.update("""
                insert into identity_account (name, preferred_lang, mobile_number, password_hash, phone_verified_at,
                                              created_by, creation_date, last_modified_by, last_modified_date)
                values ('Member', 'en', ?, ?, now(), 'SYSTEM', now(), 'SYSTEM', now())
                """, phone, encoder.encode(password));
        database.update("""
                insert into identity_grant (account_id, role_name)
                select id, 'USER' from identity_account where mobile_number = ?
                """, phone);
        var csrf = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        var token = mapper.readTree(csrf.getContentAsByteArray()).at("/payload/token").asText();
        mvc.perform(post("/api/auth/sign-in").cookie(csrf.getCookie("__Host-agrotrends_csrf"))
                        .header("X-CSRF-TOKEN", token).contentType("application/json")
                        .content(mapper.writeValueAsBytes(Map.of("identifier", phone, "password", password))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void missingMailConfigurationDoesNotCreateAnUnreachableAccount() throws Exception {
        submit("sign-up", Map.of("name", "Sam", "email", "sam@example.org", "password", password()))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.success").value(false));
        assertThat(database.queryForObject("select count(*) from identity_account", Integer.class)).isZero();
    }
}
