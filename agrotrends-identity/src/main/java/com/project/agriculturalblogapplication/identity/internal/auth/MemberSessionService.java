package com.project.agriculturalblogapplication.identity.internal.auth;

import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import com.project.agriculturalblogapplication.identity.api.MemberAuthentication;
import com.project.agriculturalblogapplication.identity.api.VerificationSms;
import com.project.agriculturalblogapplication.identity.internal.entities.Account;
import com.project.agriculturalblogapplication.identity.internal.model.SignInRequest;
import com.project.agriculturalblogapplication.identity.internal.model.UserResponse;
import com.project.agriculturalblogapplication.identity.internal.repositories.AccountRepository;
import com.project.agriculturalblogapplication.identity.internal.service.AttemptLimiter;
import com.project.agriculturalblogapplication.identity.internal.service.PhoneNumbers;
import com.project.agriculturalblogapplication.identity.internal.service.UserSessionService;
import com.project.agriculturalblogapplication.identity.internal.service.UserSessionService.IssuedSession;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MemberSessionService implements MemberAuthentication {

    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    private static final String MEMBER_ROLE = "USER";

    private final AccountRepository accounts;
    private final UserSessionService sessions;
    private final AttemptLimiter limiter;
    private final PasswordEncoder passwords;
    private final AccessTokens tokens;
    private final Optional<VerificationSms> sms;
    private String dummyHash;

    @PostConstruct
    void initialize() {
        dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public BrowserSession signIn(SignInRequest request, String ip, String lang) {
        String supplied = request.getIdentifier().strip().toLowerCase(Locale.ROOT);
        boolean email = supplied.contains("@");
        String phone = email ? null : PhoneNumbers.normalise(supplied);
        String identifier = phone != null ? phone : supplied;
        String identifierKey = "login:id:" + identifier;
        Runnable releaseIpAttempt = limiter.reserve("login:ip:" + ip, 20, LOGIN_WINDOW, lang);
        try {
            limiter.check(identifierKey, 5, LOGIN_WINDOW, lang);
        } catch (ApplicationException ex) {
            releaseIpAttempt.run();
            throw ex;
        }

        Account account = findByIdentifier(identifier, email, phone).orElse(null);
        String candidate = request.getPassword();
        boolean validLength = candidate.getBytes(StandardCharsets.UTF_8).length <= 72;
        String passwordHash = account != null && account.getPasswordHash() != null
                ? account.getPasswordHash() : dummyHash;
        boolean matches = passwords.matches(validLength ? candidate : "", passwordHash);
        if (!validLength || !matches || account == null || account.getPasswordHash() == null
                || !isVerifiedContact(account, email) || !account.getRoles().contains(MEMBER_ROLE)) {
            throw new ApplicationException(HttpStatus.UNAUTHORIZED, ErrorCode.ERROR_INVALID_CREDENTIALS, lang);
        }

        BrowserSession result = openSession(account);
        limiter.reset(identifierKey);
        releaseIpAttempt.run();
        return result;
    }

    @Transactional
    public BrowserSession refresh(String refreshToken, String lang) {
        IssuedSession rotated = sessions.rotate(refreshToken, lang);
        Account account = findMember(rotated.accountId())
                .orElseThrow(() -> new ApplicationException(HttpStatus.UNAUTHORIZED, ErrorCode.ERROR_INVALID_TOKEN, lang));
        return browserSession(account, rotated);
    }

    public void signOut(Member member) {
        sessions.revoke(member.accountId(), member.sessionId());
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(Member member, String lang) {
        return findMember(member.accountId()).map(UserResponse::from)
                .orElseThrow(() -> new ApplicationException(HttpStatus.UNAUTHORIZED, ErrorCode.ERROR_AUTHENTICATION_REQUIRED, lang));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Member> authenticateAccessToken(String token) {
        return tokens.read(token)
                .filter(access -> sessions.isActive(access.accountId(), access.sessionId()))
                .flatMap(access -> findMember(access.accountId())
                        .map(account -> new Member(account.getId(), access.sessionId(), account.getRoles())));
    }

    private Optional<Account> findByIdentifier(String identifier, boolean email, String phone) {
        if (email) {
            return accounts.findByEmail(identifier);
        }
        return phone != null && sms.isPresent() ? accounts.findByMobileNumber(phone) : Optional.empty();
    }

    private boolean isVerifiedContact(Account account, boolean email) {
        return email ? account.getEmailVerifiedAt() != null : account.getPhoneVerifiedAt() != null;
    }

    private Optional<Account> findMember(long accountId) {
        return accounts.findById(accountId).filter(account -> account.getRoles().contains(MEMBER_ROLE)
                && (account.getEmailVerifiedAt() != null || account.getPhoneVerifiedAt() != null));
    }

    BrowserSession openSession(Account account) {
        return browserSession(account, sessions.open(account.getId()));
    }

    private BrowserSession browserSession(Account account, IssuedSession session) {
        return new BrowserSession(new WebTokenResponse(tokens.issue(session), "Bearer", UserResponse.from(account)), session);
    }

    public record BrowserSession(WebTokenResponse payload, IssuedSession session) {}

    public record WebTokenResponse(String accessToken, String tokenType, UserResponse user) {

        @Override
        public String toString() {
            return "WebTokenResponse[tokenType=" + tokenType + "]";
        }
    }
}
