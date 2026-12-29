package com.project.agriculturalblogapplication.api;

import com.project.agriculturalblogapplication.identity.api.VerificationMail;
import com.project.agriculturalblogapplication.identity.api.VerificationSms;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PhoneVerificationHttpTest extends PostgresHttpTest {

    @MockitoBean
    VerificationSms sms;

    @MockitoBean
    VerificationMail mail;

    @Test
    void testSenderSupportsPhoneOnlyAndRejectsDuplicateAndReplayedCode() throws Exception {
        String phone = "+8801712345678";
        register("01712345678");
        verifyNoInteractions(mail);
        String code = codeFor(phone, 1);
        assertThat(database.queryForObject("select phone_code_hash from identity_account where mobile_number = ?",
                String.class, phone)).matches("[0-9a-f]{64}");
        submit("sign-up", Map.of("name", "Sam", "mobileNumber", phone, "password", password()))
                .andExpect(status().isBadRequest());
        var confirmation = Map.of("mobileNumber", "01712345678", "code", code);
        submit("verify-phone", confirmation).andExpect(status().isOk());
        submit("verify-phone", confirmation).andExpect(status().isBadRequest());
        submit("resend-phone-code", Map.of("mobileNumber", phone)).andExpect(status().isOk());
        verify(sms, times(1)).sendCode(eq(phone), anyString());
        assertThat(database.queryForObject("""
                select phone_verified_at is not null and phone_code_hash is null
                from identity_account where mobile_number = ?
                """, Boolean.class, phone)).isTrue();
    }

    @Test
    void bothContactsAreVerifiedIndependently() throws Exception {
        String phone = "+8801712345679";
        String email = "both@example.org";
        submit("sign-up", Map.of("name", "Sam", "mobileNumber", phone, "email", email, "password", password()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.payload.email").value(email))
                .andExpect(jsonPath("$.payload.mobileNumber").value(phone));
        verify(mail).sendEmailVerification(eq(email), anyString());
        submit("verify-phone", Map.of("mobileNumber", phone, "code", codeFor(phone, 1))).andExpect(status().isOk());
        assertThat(database.queryForObject("""
                select phone_verified_at is not null and email_verified_at is null and email_token_hash is not null
                from identity_account where email = ?
                """, Boolean.class, email)).isTrue();
    }

    @Test
    void fifthWrongAttemptInvalidatesCodeAndExpiredReplacementFails() throws Exception {
        String phone = "+8801712345680";
        register(phone);
        String code = codeFor(phone, 1);
        String wrong = "000000".equals(code) ? "000001" : "000000";
        for (int i = 0; i < 5; i++) {
            submit("verify-phone", Map.of("mobileNumber", phone, "code", wrong)).andExpect(status().isBadRequest());
        }
        submit("verify-phone", Map.of("mobileNumber", phone, "code", code)).andExpect(status().isBadRequest());
        submit("resend-phone-code", Map.of("mobileNumber", phone)).andExpect(status().isOk());
        database.update("update identity_account set phone_expires_at = now() - interval '1 second' where mobile_number = ?", phone);
        submit("verify-phone", Map.of("mobileNumber", phone, "code", codeFor(phone, 2)))
                .andExpect(status().isBadRequest());
        assertThat(database.queryForObject("select phone_verified_at is null from identity_account where mobile_number = ?",
                Boolean.class, phone)).isTrue();
    }

    @Test
    void limitsResendsAndChecksForUnknownNumbers() throws Exception {
        String phone = "01712345681";
        for (int i = 0; i < 3; i++) {
            submit("resend-phone-code", Map.of("mobileNumber", phone)).andExpect(status().isOk());
        }
        submit("resend-phone-code", Map.of("mobileNumber", phone)).andExpect(status().isTooManyRequests());
        for (int i = 0; i < 20; i++) {
            submit("verify-phone", Map.of("mobileNumber", phone, "code", "123456")).andExpect(status().isBadRequest());
        }
        submit("verify-phone", Map.of("mobileNumber", phone, "code", "123456")).andExpect(status().isTooManyRequests());
        verifyNoInteractions(sms);
    }

    private void register(String phone) throws Exception {
        submit("sign-up", Map.of("name", "Sam", "mobileNumber", phone, "password", password()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.payload.email").isEmpty());
    }

    private String codeFor(String phone, int count) {
        var codes = ArgumentCaptor.forClass(String.class);
        verify(sms, times(count)).sendCode(eq(phone), codes.capture());
        assertThat(codes.getValue()).matches("[0-9]{6}");
        return codes.getValue();
    }
}
