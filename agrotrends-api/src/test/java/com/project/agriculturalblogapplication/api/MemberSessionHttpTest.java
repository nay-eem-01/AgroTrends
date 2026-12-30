package com.project.agriculturalblogapplication.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.project.agriculturalblogapplication.identity.api.VerificationMail;
import com.project.agriculturalblogapplication.identity.api.VerificationSms;
import com.project.agriculturalblogapplication.identity.internal.auth.GoogleIdTokenVerifier;
import com.project.agriculturalblogapplication.identity.internal.auth.GoogleIdTokenVerifier.GoogleIdentity;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "app.cors.allowed-origins=https://preview.example.org")
class MemberSessionHttpTest extends PostgresHttpTest {

    private static final String CSRF_COOKIE = "__Host-agrotrends_csrf";
    private static final String CSRF_HEADER = "X-CSRF-TOKEN";
    private static final String REFRESH_COOKIE = "agrotrends_refresh";
    private static final String INVALID_CREDENTIALS = "Invalid e-mail, phone number or password.";

    @MockitoBean
    VerificationMail mail;

    @MockitoBean
    VerificationSms sms;

    @MockitoBean
    GoogleIdTokenVerifier googleTokens;

    @Test
    void signsInRotatesTheCookieAndSignsOutOnlyTheCurrentSession() throws Exception {
        var account = register(true);
        var first = signedIn(account);
        var second = signedIn(account);
        var firstAccess = access(first);
        var secondAccess = access(second);
        var originalRefresh = first.getCookie(REFRESH_COOKIE);

        me(firstAccess).andExpect(status().isOk()).andExpect(jsonPath("$.payload.email").value(account.email()))
                .andExpect(jsonPath("$.payload.roles[0]").value("USER"))
                .andExpect(jsonPath("$.payload.passwordHash").doesNotExist());

        var rotationProof = csrf();
        var rotated = refresh(originalRefresh, rotationProof).andExpect(status().isOk())
                .andExpect(jsonPath("$.payload.refreshToken").doesNotExist()).andReturn().getResponse();
        var latestRefresh = rotated.getCookie(REFRESH_COOKIE);
        assertThat(latestRefresh.getValue().equals(originalRefresh.getValue())).isFalse();
        refresh(originalRefresh, rotationProof).andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        var latestAccess = access(rotated);

        mvc.perform(post("/api/auth/sign-out").header(HttpHeaders.AUTHORIZATION, "Bearer " + latestAccess))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/sign-out").header(HttpHeaders.AUTHORIZATION, "Bearer " + latestAccess))
                .andExpect(status().isForbidden());
        var logout = mvc.perform(withCsrf(post("/api/auth/sign-out"), rotationProof)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + latestAccess))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true)).andReturn().getResponse();
        assertThat(logout.getCookie(REFRESH_COOKIE).getMaxAge()).isZero();
        assertThat(logout.getCookie(CSRF_COOKIE).getMaxAge()).isZero();

        me(latestAccess).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.success").value(false));
        me(firstAccess).andExpect(status().isUnauthorized());
        refresh(latestRefresh, csrf()).andExpect(status().isUnauthorized());
        me(secondAccess).andExpect(status().isOk());
        refresh(second.getCookie(REFRESH_COOKIE), csrf()).andExpect(status().isOk());
    }

    @Test
    void rejectsUnconfirmedUnknownAndWrongCredentialAttemptsUniformlyAndThrottlesThem() throws Exception {
        int before = database.queryForObject("select count(*) from identity_session", Integer.class);
        var unconfirmed = register(false);
        var verified = register(true);
        var csrf = csrf();
        var unknown = new Credentials(UUID.randomUUID() + "@example.org", password());
        for (var credentials : List.of(unconfirmed, unknown,
                new Credentials(verified.email(), password()), new Credentials(verified.email(), "é".repeat(50)))) {
            signIn(credentials, csrf).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value(INVALID_CREDENTIALS))
                    .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        }
        for (int attempt = 0; attempt < 4; attempt++) {
            signIn(unknown, csrf).andExpect(status().isUnauthorized());
        }
        signIn(unknown, csrf).andExpect(status().isTooManyRequests());
        assertThat(database.queryForObject("select count(*) from identity_session", Integer.class)).isEqualTo(before);
    }

    @Test
    void deniesMissingCsrfAndRefreshTokensFromTheBody() throws Exception {
        var account = register(true);
        mvc.perform(post("/api/auth/sign-in").contentType("application/json")
                        .content(mapper.writeValueAsBytes(Map.of("identifier", account.email(), "password", account.password()))))
                .andExpect(status().isForbidden());
        var login = signedIn(account);
        var proof = csrf();
        mvc.perform(post("/api/auth/refresh-token").cookie(login.getCookie(REFRESH_COOKIE)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/refresh-token").cookie(login.getCookie(REFRESH_COOKIE), proof.cookie())
                        .header(CSRF_HEADER, "wrong"))
                .andExpect(status().isForbidden());
        mvc.perform(withCsrf(post("/api/auth/refresh-token"), proof).contentType("application/json")
                        .content(mapper.writeValueAsBytes(Map.of("refreshToken", login.getCookie(REFRESH_COOKIE).getValue()))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/user/me").cookie(login.getCookie(REFRESH_COOKIE))).andExpect(status().isUnauthorized());
        me("malformed").andExpect(status().isUnauthorized());
        refresh(login.getCookie(REFRESH_COOKIE), proof).andExpect(status().isOk());
    }

    @Test
    void refusesExpiredWrongPurposeAndForeignSignatures(@Value("${app.jwt.secret}") String secret) throws Exception {
        var login = signedIn(register(true));
        SecretKey bundledKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        var claims = Jwts.parser().verifyWith(bundledKey).build().parseSignedClaims(access(login)).getPayload();
        String account = claims.getSubject();
        long session = claims.get("sid", Long.class);
        Instant now = Instant.now();
        SecretKey unrelatedKey = Jwts.SIG.HS256.key().build();

        assertThat(Duration.between(claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant()))
                .isEqualTo(Duration.ofMinutes(15));
        me(testToken(bundledKey, account, session, "access", now.minusSeconds(60))).andExpect(status().isUnauthorized());
        me(testToken(bundledKey, account, session, "refresh", now.plusSeconds(60))).andExpect(status().isUnauthorized());
        me(testToken(unrelatedKey, account, session, "access", now.plusSeconds(60))).andExpect(status().isUnauthorized());
        me(testToken(bundledKey, "999", session, "access", now.plusSeconds(60))).andExpect(status().isUnauthorized());
        me(access(login)).andExpect(status().isOk());
    }

    private String testToken(SecretKey key, String account, long session, String type, Instant expiration) {
        return Jwts.builder().subject(account).id(UUID.randomUUID().toString())
                .claim("sid", session).claim("type", type).expiration(Date.from(expiration)).signWith(key).compact();
    }

    @Test
    void parallelRefreshProducesOnlyOneReplacementCookie() throws Exception {
        var login = signedIn(register(true));
        var proof = csrf();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var refreshCookie = login.getCookie(REFRESH_COOKIE);
            var first = executor.submit(() -> refreshAfter(start, refreshCookie, proof));
            var second = executor.submit(() -> refreshAfter(start, refreshCookie, proof));
            start.countDown();

            var left = first.get(10, TimeUnit.SECONDS);
            var right = second.get(10, TimeUnit.SECONDS);
            assertThat(List.of(left.getStatus(), right.getStatus())).containsExactlyInAnyOrder(200, 401);
            var winner = left.getStatus() == 200 ? left : right;
            var rejected = left.getStatus() == 401 ? left : right;
            assertThat(winner.getCookie(REFRESH_COOKIE) != null).isTrue();
            assertThat(rejected.containsHeader(HttpHeaders.SET_COOKIE)).isFalse();
            me(access(winner)).andExpect(status().isOk());
        }
    }

    @Test
    void publishesTheActualSessionResponseAndOnlyAllowsConfiguredOrigins(@Autowired WebApplicationContext context)
            throws Exception {
        var docs = MockMvcBuilders.webAppContextSetup(context).build().perform(get("/v3/api-docs"))
                .andExpect(status().isOk()).andReturn().getResponse();
        JsonNode schema = mapper.readTree(docs.getContentAsByteArray());
        var signIn = schema.at("/paths/~1api~1auth~1sign-in/post");
        var reference = signIn.at("/responses/200/content/application~1json/schema/$ref").asText();
        assertThat(reference).startsWith("#/components/schemas/");
        var payloadRef = schema.at(reference.substring(1) + "/properties/payload/$ref").asText();
        var fields = schema.at(payloadRef.substring(1) + "/properties");
        assertThat(fields.properties().stream().map(Map.Entry::getKey))
                .containsExactlyInAnyOrder("accessToken", "tokenType", "user");
        assertThat(schema.at("/paths/~1api~1user~1me/get/security/0/jwtToken").isArray()).isTrue();

        mvc.perform(options("/api/auth/refresh-token").header("Origin", "https://preview.example.org")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", CSRF_HEADER))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options("/api/auth/refresh-token").header("Origin", "https://other.example.org")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void signsInGoogleHostedMembersByStableSubject() throws Exception {
        String email = UUID.randomUUID() + "@gmail.com";
        String subject = UUID.randomUUID().toString();
        var signIn = google(new GoogleIdentity(subject, email, true, "Mina"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.payload.user.email").value(email))
                .andExpect(jsonPath("$.payload.user.emailVerified").value(true))
                .andExpect(jsonPath("$.payload.user.hasPassword").value(false)).andReturn().getResponse();
        long id = mapper.readTree(signIn.getContentAsByteArray()).at("/payload/user/id").asLong();
        me(access(signIn)).andExpect(status().isOk()).andExpect(jsonPath("$.payload.id").value(id));
        google(new GoogleIdentity(subject, "another@gmail.com", true, "Mina"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.payload.user.id").value(id))
                .andExpect(jsonPath("$.payload.user.email").value(email));
        google(new GoogleIdentity(UUID.randomUUID().toString(), email, true, "Mina"), null)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requiresMatchingVerifiedAgroTrendsSessionToLinkThirdPartyEmail() throws Exception {
        var owner = register(true);
        var another = register(true);
        var google = new GoogleIdentity(UUID.randomUUID().toString(), owner.email(), false, "Asha");
        var otherAccess = access(signedIn(another));
        google(google, null).andExpect(status().isForbidden()).andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        google(google, otherAccess).andExpect(status().isUnauthorized());
        google(new GoogleIdentity(UUID.randomUUID().toString(), "new@example.org", false, "Asha"), null)
                .andExpect(status().isForbidden());

        var ownerAccess = access(signedIn(owner));
        google(google, ownerAccess).andExpect(status().isOk())
                .andExpect(jsonPath("$.payload.user.hasPassword").value(true))
                .andExpect(jsonPath("$.payload.user.email").value(owner.email()));
        google(google, null).andExpect(status().isOk());
        me(ownerAccess).andExpect(status().isOk());
    }

    @Test
    void phoneSignInRequiresVerifiedNumberAndGoogleClaimClearsPriorCredentials() throws Exception {
        String phone = "+8801712345400";
        var account = new Credentials(UUID.randomUUID() + "@gmail.com", password());
        submit("sign-up", Map.of("email", account.email(), "name", "Member", "password", account.password(),
                "mobileNumber", phone)).andExpect(status().isOk());

        var phoneCredentials = new Credentials("01712 345400", account.password());
        signIn(phoneCredentials, csrf()).andExpect(status().isUnauthorized());
        var smsCode = ArgumentCaptor.forClass(String.class);
        verify(sms).sendCode(eq(phone), smsCode.capture());
        submit("verify-phone", Map.of("mobileNumber", phone, "code", smsCode.getValue())).andExpect(status().isOk());
        var phoneSession = signIn(phoneCredentials, csrf()).andExpect(status().isOk())
                .andExpect(jsonPath("$.payload.user.phoneVerified").value(true)).andReturn().getResponse();
        var phoneAccess = access(phoneSession);
        me(phoneAccess).andExpect(status().isOk());

        google(new GoogleIdentity(UUID.randomUUID().toString(), account.email(), true, "Mina"), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.payload.user.hasPassword").value(false))
                .andExpect(jsonPath("$.payload.user.phoneVerified").value(false))
                .andExpect(jsonPath("$.payload.user.mobileNumber").isEmpty());
        me(phoneAccess).andExpect(status().isUnauthorized());
        refresh(phoneSession.getCookie(REFRESH_COOKIE), csrf()).andExpect(status().isUnauthorized());
        signIn(phoneCredentials, csrf()).andExpect(status().isUnauthorized());
        signIn(account, csrf()).andExpect(status().isUnauthorized());
    }

    @Test
    void googleRequiresCsrfAndUsesTheRegularRefreshEndpoint() throws Exception {
        mvc.perform(post("/api/auth/google").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        var google = new GoogleIdentity(UUID.randomUUID().toString(), UUID.randomUUID() + "@gmail.com", true, "Mina");
        var session = google(google, null).andExpect(status().isOk()).andReturn().getResponse();
        var rotated = refresh(session.getCookie(REFRESH_COOKIE), csrf()).andExpect(status().isOk())
                .andReturn().getResponse();
        me(access(rotated)).andExpect(status().isOk()).andExpect(jsonPath("$.payload.email").value(google.email()));
    }

    private ResultActions google(GoogleIdentity identity, String accessToken) throws Exception {
        String exampleToken = UUID.randomUUID().toString();
        when(googleTokens.verify(exampleToken, "en")).thenReturn(identity);
        var request = withCsrf(post("/api/auth/google"), csrf()).contentType("application/json")
                .content(mapper.writeValueAsBytes(Map.of("idToken", exampleToken)));
        if (accessToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        }
        return mvc.perform(request);
    }

    private MockHttpServletResponse refreshAfter(CountDownLatch start, Cookie cookie, Csrf proof) throws Exception {
        start.await();
        return refresh(cookie, proof).andReturn().getResponse();
    }

    private ResultActions refresh(Cookie cookie, Csrf proof) throws Exception {
        return mvc.perform(withCsrf(post("/api/auth/refresh-token"), proof).cookie(cookie));
    }

    private ResultActions me(String accessToken) throws Exception {
        return mvc.perform(get("/api/user/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    private String access(MockHttpServletResponse response) throws Exception {
        return mapper.readTree(response.getContentAsByteArray()).at("/payload/accessToken").asText();
    }

    private MockHttpServletResponse signedIn(Credentials account) throws Exception {
        var response = signIn(account, csrf()).andExpect(status().isOk())
                .andExpect(jsonPath("$.payload.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.payload.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.payload.user.emailVerified").value(true)).andReturn().getResponse();
        var cookie = response.getCookie(REFRESH_COOKIE);
        assertThat(cookie != null && cookie.isHttpOnly() && cookie.getSecure()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
        assertThat(response.getCookie(CSRF_COOKIE).getMaxAge()).isZero();
        return response;
    }

    private ResultActions signIn(Credentials account, Csrf proof) throws Exception {
        return mvc.perform(withCsrf(post("/api/auth/sign-in"), proof).contentType("application/json")
                .content(mapper.writeValueAsBytes(Map.of("identifier", account.email(), "password", account.password(),
                        "userId", "999", "role", "ADMIN"))).with(request -> {
                    request.setRemoteAddr(client);
                    return request;
                }));
    }

    private Csrf csrf() throws Exception {
        var response = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk())
                .andExpect(jsonPath("$.payload.headerName").value(CSRF_HEADER)).andReturn().getResponse();
        var cookie = response.getCookie(CSRF_COOKIE);
        assertThat(cookie != null && cookie.isHttpOnly() && cookie.getSecure()).isTrue();
        return new Csrf(cookie, mapper.readTree(response.getContentAsByteArray()).at("/payload/token").asText());
    }

    private MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request, Csrf proof) {
        return request.cookie(proof.cookie()).header(CSRF_HEADER, proof.value());
    }

    private Credentials register(boolean verifyEmail) throws Exception {
        var account = new Credentials(UUID.randomUUID() + "@example.org", password());
        submit("sign-up", Map.of("email", account.email(), "name", "Member", "password", account.password()))
                .andExpect(status().isOk());
        if (verifyEmail) {
            var token = ArgumentCaptor.forClass(String.class);
            verify(mail).sendEmailVerification(eq(account.email()), token.capture());
            submit("verify-email", Map.of("token", token.getValue())).andExpect(status().isOk());
        }
        return account;
    }

    private record Credentials(String email, String password) {}

    private record Csrf(Cookie cookie, String value) {}
}
