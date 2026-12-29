package com.project.agriculturalblogapplication.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
        "spring.mail.host=smtp.invalid",
        "app.mail.from=verification@example.org",
        "app.frontend-url=https://preview.example.org",
        "app.cors.allowed-origins=https://preview.example.org"
})
class RegistrationHttpTest extends PostgresHttpTest {

    @MockitoBean
    JavaMailSenderImpl mail;

    @Autowired
    PasswordEncoder encoder;

    @Test
    void registrationAndVerificationUseServerManagedAuditFields() throws Exception {
        String email = "audit@example.org";
        submit("sign-up", Map.of("name", "Sam", "email", email, "password", password(),
                "createdBy", "forged", "lastModifiedBy", "forged"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.payload.createdAt").isString())
                .andExpect(jsonPath("$.payload.createdBy").doesNotExist());
        String query = """
                select created_by, creation_date, last_modified_by, last_modified_date
                from identity_account where email = ?
                """;
        var before = database.queryForMap(query, email);
        assertThat(before).containsEntry("created_by", "SYSTEM").containsEntry("last_modified_by", "SYSTEM");
        submit("verify-email", Map.of("token", tokenFor(email, 1), "lastModifiedBy", "forged"))
                .andExpect(status().isOk());
        var after = database.queryForMap(query, email);
        assertThat(after).containsEntry("created_by", "SYSTEM").containsEntry("last_modified_by", "SYSTEM")
                .containsEntry("creation_date", before.get("creation_date"));
        assertThat((Timestamp) after.get("last_modified_date")).isAfter((Timestamp) before.get("last_modified_date"));
    }

    @Test
    void signUpAssignsMemberAndSharesProfileIdWithoutStartingASession() throws Exception {
        String password = password();
        var response = submit("sign-up?lang=bn", Map.of("name", " Mina ", "email", " Mina@Example.org ",
                "password", password, "role", "ADMIN", "userId", "999"))
                .andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(jsonPath("$.status").value("OK")).andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.payload.name").value("Mina"))
                .andExpect(jsonPath("$.payload.email").value("mina@example.org"))
                .andExpect(jsonPath("$.payload.roles").value(org.hamcrest.Matchers.contains("USER")))
                .andExpect(jsonPath("$.payload.hasPassword").value(true))
                .andExpect(jsonPath("$.payload.emailVerified").value(false))
                .andExpect(jsonPath("$.payload.phoneVerified").value(false))
                .andExpect(jsonPath("$.payload.password").doesNotExist())
                .andExpect(jsonPath("$.payload.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.payload.token").doesNotExist())
                .andReturn().getResponse();
        var user = mapper.readTree(response.getContentAsByteArray()).get("payload");
        long id = user.get("id").asLong();
        assertThat(user.get("authorId").asLong()).isEqualTo(id);
        var account = database.queryForMap("""
                select password_hash, role_name, preferred_lang, email_token_hash,
                       extract(epoch from (email_expires_at - creation_date))::integer lifetime
                from identity_account join identity_grant on id = account_id where id = ?
                """, id);
        assertThat(account).containsEntry("role_name", "USER").containsEntry("preferred_lang", "bn");
        assertThat(encoder.matches(password, (String) account.get("password_hash"))).isTrue();
        assertThat((Integer) account.get("lifetime")).isBetween(86400, 86410);
        String token = tokenFor("mina@example.org", 1);
        assertThat((String) account.get("email_token_hash")).matches("[0-9a-f]{64}").isNotEqualTo(token);
        submit("verify-email", Map.of("token", token)).andExpect(status().isOk());
        submit("verify-email", Map.of("token", token)).andExpect(status().isBadRequest());
        assertThat(database.queryForObject("""
                select email_verified_at is not null and email_token_hash is null from identity_account where id = ?
                """, Boolean.class, id)).isTrue();
        submit("resend-verification", Map.of("email", "mina@example.org")).andExpect(status().isOk());
        verify(mail, times(1)).send(any(SimpleMailMessage.class));
    }

    @Test
    void rejectsInvalidInputAndDuplicateContacts() throws Exception {
        for (String email : new String[]{"", "invalid", "a@b", ".a@example.org", "a..a@example.org", "x@\r\ny.example"}) {
            submit("sign-up", Map.of("name", "Sam", "email", email, "password", password()))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        }
        for (String invalid : new String[]{"Aa1!xyz", "Aa1!abcdefghijklm", "aa1!aaaa", "Aaaa!aaa", "Aaaa1aaa", "A1! aaaA"}) {
            submit("sign-up", Map.of("name", "Sam", "email", "sam@example.org", "password", invalid))
                    .andExpect(status().isBadRequest());
        }
        submit("sign-up", Map.of("name", "Sam", "email", "sam@example.org", "password", password(),
                "mobileNumber", "invalid")).andExpect(status().isBadRequest());
        verifyNoInteractions(mail);
        register("sam@example.org");
        submit("sign-up", Map.of("name", "Sam", "email", "SAM@example.org", "password", password()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.payload").isEmpty());
        verify(mail, times(1)).send(any(SimpleMailMessage.class));
    }

    @Test
    void concurrentSignupsCreateOneAccountAndOneDelivery() throws Exception {
        String email = "duplicate@example.org";
        var fields = Map.of("name", "Sam", "email", email, "password", password());
        Callable<Integer> register = () -> submit("sign-up", fields).andReturn().getResponse().getStatus();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(register);
            var second = pool.submit(register);
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 400);
        }
        verify(mail, times(1)).send(any(SimpleMailMessage.class));
        assertThat(database.queryForObject("select count(*) from identity_account where email = ?",
                Integer.class, email)).isOne();
    }

    @Test
    void resendReplacesOldLinkAndExpiredLinkCannotVerify() throws Exception {
        String email = "expire@example.org";
        register(email);
        String old = tokenFor(email, 1);
        submit("resend-verification", Map.of("email", email)).andExpect(status().isOk());
        String current = tokenFor(email, 2);
        assertThat(current).isNotEqualTo(old);
        submit("verify-email", Map.of("token", old)).andExpect(status().isBadRequest());
        database.update("update identity_account set email_expires_at = now() - interval '1 minute' where email = ?", email);
        submit("verify-email", Map.of("token", current)).andExpect(status().isBadRequest());
        assertThat(database.queryForObject("select email_verified_at is null from identity_account where email = ?",
                Boolean.class, email)).isTrue();
    }

    @Test
    void onlyOneConcurrentRequestCanUseTheLink() throws Exception {
        String email = "replay@example.org";
        register(email);
        String token = tokenFor(email, 1);
        Callable<Integer> confirm = () -> submit("verify-email", Map.of("token", token))
                .andReturn().getResponse().getStatus();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(confirm);
            var second = pool.submit(confirm);
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 400);
        }
    }

    @Test
    void resendLimitsUnknownContactsAndNetworksWithoutDisclosingMembership() throws Exception {
        for (int i = 0; i < 3; i++) {
            submit("resend-verification", Map.of("email", "unknown@example.org")).andExpect(status().isOk());
        }
        submit("resend-verification", Map.of("email", "UNKNOWN@example.org")).andExpect(status().isTooManyRequests());
        for (int i = 0; i < 6; i++) {
            submit("resend-verification", Map.of("email", "missing" + i + "@example.org")).andExpect(status().isOk());
        }
        submit("resend-verification", Map.of("email", "another@example.org")).andExpect(status().isTooManyRequests());
        verifyNoInteractions(mail);
    }

    @Test
    void deliveryFailureKeepsAccountAvailableForResend() throws Exception {
        doThrow(new MailSendException("offline")).doNothing().when(mail).send(any(SimpleMailMessage.class));
        register("retry@example.org");
        submit("resend-verification", Map.of("email", "retry@example.org")).andExpect(status().isOk());
        submit("verify-email", Map.of("token", tokenFor("retry@example.org", 2))).andExpect(status().isOk());
    }

    @Test
    void rejectsMalformedJsonAndUntrustedOrigins() throws Exception {
        mvc.perform(post("/api/auth/sign-up").contentType("application/json").content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Invalid request."));
        mvc.perform(post("/api/auth/sign-up").header("Origin", "https://other.example.org")
                .contentType("application/json").content("{}")).andExpect(status().isForbidden());
    }

    @Test
    void signupSchemaMatchesTheWireEnvelope(@Autowired WebApplicationContext context) throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isForbidden());
        var docs = MockMvcBuilders.webAppContextSetup(context).build().perform(get("/v3/api-docs"))
                .andExpect(status().isOk()).andReturn().getResponse();
        JsonNode spec = mapper.readTree(docs.getContentAsByteArray());
        String reference = spec.at("/paths/~1api~1auth~1sign-up/post/responses/200/content/application~1json/schema/$ref").asText();
        assertThat(reference).startsWith("#/components/schemas/");
        var envelope = spec.at(reference.substring(1)).get("properties");
        var user = spec.at(envelope.at("/payload/$ref").asText().substring(1)).get("properties");
        var result = submit("sign-up", Map.of("name", "Asha", "email", "schema@example.org", "password", password()))
                .andExpect(status().isOk()).andReturn().getResponse();
        JsonNode body = mapper.readTree(result.getContentAsByteArray());
        assertThat(envelope.properties().stream().map(Map.Entry::getKey))
                .containsExactlyInAnyOrderElementsOf(body.properties().stream().map(Map.Entry::getKey).toList());
        assertThat(user.properties().stream().map(Map.Entry::getKey))
                .containsExactlyInAnyOrderElementsOf(body.get("payload").properties().stream().map(Map.Entry::getKey).toList());
    }

    private void register(String email) throws Exception {
        submit("sign-up", Map.of("name", "Sam", "email", email, "password", password())).andExpect(status().isOk());
    }

    private String tokenFor(String email, int count) {
        var mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, times(count)).send(mailCaptor.capture());
        var message = mailCaptor.getValue();
        assertThat(message.getTo()).containsExactly(email);
        String prefix = "https://preview.example.org/verify-email?token=";
        assertThat(message.getText()).contains(prefix);
        return message.getText().split("token=")[1].lines().findFirst().orElseThrow();
    }
}
