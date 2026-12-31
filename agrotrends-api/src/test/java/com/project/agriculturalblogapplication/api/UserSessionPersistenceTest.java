package com.project.agriculturalblogapplication.api;

import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.VerificationMail;
import com.project.agriculturalblogapplication.identity.internal.service.UserSessionService;
import com.project.agriculturalblogapplication.identity.internal.service.UserSessionService.IssuedSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserSessionPersistenceTest extends PostgresHttpTest {

    @MockitoBean
    VerificationMail mail;

    @Autowired
    UserSessionService sessions;

    @Test
    void rotatesOnlyOnceAndKeepsTheSameSession() throws Exception {
        long account = register();
        IssuedSession original = sessions.open(account);
        assertStoredHash(original);
        assertThat(original.toString().contains(original.refreshToken())).isFalse();
        assertThat(sessions.isActive(account, original.id())).isTrue();

        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var first = executor.submit(() -> tryRefresh(original, start));
            var second = executor.submit(() -> tryRefresh(original, start));
            start.countDown();

            var firstResult = first.get(10, TimeUnit.SECONDS);
            var secondResult = second.get(10, TimeUnit.SECONDS);
            assertThat(firstResult.isPresent()).isNotEqualTo(secondResult.isPresent());
            IssuedSession rotated = firstResult.orElseGet(secondResult::orElseThrow);
            assertThat(rotated.id()).isEqualTo(original.id());
            assertThat(rotated.accountId()).isEqualTo(account);
            assertThat(rotated.refreshToken().equals(original.refreshToken())).isFalse();
            assertStoredHash(rotated);
            assertRejected(original.refreshToken());
            assertThat(sessions.rotate(rotated.refreshToken(), "en").id()).isEqualTo(original.id());
        }
    }

    @Test
    void revokesOnlyTheCallersCurrentSession() throws Exception {
        long account = register();
        long otherAccount = register();
        IssuedSession current = sessions.open(account);
        IssuedSession second = sessions.open(account);
        IssuedSession other = sessions.open(otherAccount);

        sessions.revoke(otherAccount, current.id());
        assertThat(sessions.isActive(account, current.id())).isTrue();
        assertThat(sessions.isActive(otherAccount, current.id())).isFalse();

        sessions.revoke(account, current.id());
        sessions.revoke(account, current.id());
        assertThat(sessions.isActive(account, current.id())).isFalse();
        assertThat(database.queryForObject("""
                select revoked_at is not null and refresh_token_hash is null
                from identity_session where id = ?
                """, Boolean.class, current.id())).isTrue();
        assertRejected(current.refreshToken());
        assertThat(sessions.rotate(second.refreshToken(), "en").id()).isEqualTo(second.id());
        assertThat(sessions.rotate(other.refreshToken(), "en").id()).isEqualTo(other.id());
    }

    @Test
    void deniesExpiredOrMissingRefreshTokens() throws Exception {
        long account = register();
        IssuedSession session = sessions.open(account);
        database.update("update identity_session set expires_at = now() - interval '1 second' where id = ?",
                session.id());

        assertThat(sessions.isActive(account, session.id())).isFalse();
        assertRejected(session.refreshToken());
        assertRejected(null);
    }

    private Optional<IssuedSession> tryRefresh(IssuedSession session, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            return Optional.of(sessions.rotate(session.refreshToken(), "en"));
        } catch (ApplicationException ex) {
            assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            return Optional.empty();
        }
    }

    private void assertStoredHash(IssuedSession session) {
        String stored = database.queryForObject("select refresh_token_hash from identity_session where id = ?",
                String.class, session.id());
        assertThat(stored != null && stored.matches("[0-9a-f]{64}") && !stored.equals(session.refreshToken())).isTrue();
    }

    private void assertRejected(String token) {
        assertThatExceptionOfType(ApplicationException.class).isThrownBy(() -> sessions.rotate(token, "en"))
                .satisfies(ex -> assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    private long register() throws Exception {
        var response = submit("sign-up", Map.of("name", "Session test", "email", UUID.randomUUID() + "@example.org",
                "password", password())).andExpect(status().isOk()).andReturn().getResponse();
        return mapper.readTree(response.getContentAsByteArray()).get("payload").get("id").asLong();
    }
}
