package com.project.agriculturalblogapplication.identity.internal.auth;

import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import com.project.agriculturalblogapplication.identity.api.MemberAuthentication.Member;
import com.project.agriculturalblogapplication.identity.internal.auth.GoogleIdTokenVerifier.GoogleIdentity;
import com.project.agriculturalblogapplication.identity.internal.auth.MemberSessionService.BrowserSession;
import com.project.agriculturalblogapplication.identity.internal.entities.Account;
import com.project.agriculturalblogapplication.identity.internal.repositories.AccountRepository;
import com.project.agriculturalblogapplication.identity.internal.service.UserSessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.sql.SQLException;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class GoogleSignInService {

    private final AccountRepository accounts;
    private final UserSessionService sessions;
    private final MemberSessionService memberSessions;

    @Transactional
    public BrowserSession signIn(GoogleIdentity google, Member caller, String lang) {
        Account linked = accounts.findByGoogleSubject(google.subject()).orElse(null);
        if (linked != null) {
            requireMember(linked, caller, lang);
            return memberSessions.openSession(linked);
        }

        Account account = accounts.findByEmail(google.email()).orElse(null);
        if (account != null) {
            requireMember(account, caller, lang);
            if (google.subject().equals(account.getGoogleSubject())) {
                return memberSessions.openSession(account);
            }
            if (account.getGoogleSubject() != null) {
                throw invalid(lang);
            }
        }

        if (!google.authoritative() && (caller == null || account == null || account.getEmailVerifiedAt() == null)) {
            throw new ApplicationException(HttpStatus.FORBIDDEN, ErrorCode.ERROR_GOOGLE_EMAIL_PROOF_REQUIRED, lang);
        }

        if (account == null) {
            if (caller != null) {
                throw invalid(lang);
            }
            account = newAccount(google, lang);
        } else if (account.getEmailVerifiedAt() == null) {
            clearUnverifiedCredentials(account);
        }

        account.setGoogleSubject(google.subject());
        if (account.getEmailVerifiedAt() == null) {
            account.setEmailVerifiedAt(Instant.now());
        }
        try {
            accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw new ApplicationException(HttpStatus.CONFLICT, ErrorCode.ERROR_CONTACT_EXISTS, lang);
            }
            throw ex;
        }
        return memberSessions.openSession(account);
    }

    private Account newAccount(GoogleIdentity google, String lang) {
        Account account = new Account();
        String name = StringUtils.hasText(google.name()) ? google.name().strip() : google.email();
        int length = Math.min(120, name.codePointCount(0, name.length()));
        account.setName(name.substring(0, name.offsetByCodePoints(0, length)));
        account.setEmail(google.email());
        account.setPreferredLang("bn".equals(lang) ? "bn" : "en");
        account.getRoles().add("USER");
        return account;
    }

    private void clearUnverifiedCredentials(Account account) {
        sessions.revokeAll(account.getId());
        account.setPasswordHash(null);
        account.setMobileNumber(null);
        account.setPhoneVerifiedAt(null);
        account.setEmailTokenHash(null);
        account.setEmailExpiresAt(null);
        account.setPhoneCodeHash(null);
        account.setPhoneExpiresAt(null);
        account.setFailedAttempts(0);
    }

    private void requireMember(Account account, Member caller, String lang) {
        var roles = account.getRoles();
        if (!roles.contains("USER") || roles.contains("ADMIN") || roles.contains("SUPER_ADMIN")
                || (caller != null && caller.accountId() != account.getId())) {
            throw invalid(lang);
        }
    }

    private ApplicationException invalid(String lang) {
        return new ApplicationException(HttpStatus.UNAUTHORIZED, ErrorCode.ERROR_INVALID_GOOGLE_TOKEN, lang);
    }
}
