package com.project.agriculturalblogapplication.identity.internal.service;

import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import com.project.agriculturalblogapplication.identity.api.VerificationMail;
import com.project.agriculturalblogapplication.identity.api.VerificationSms;
import com.project.agriculturalblogapplication.identity.internal.entities.Account;
import com.project.agriculturalblogapplication.identity.internal.repositories.AccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
@RequiredArgsConstructor
@Slf4j
public class VerificationService {

    private final AccountRepository accounts;
    private final AttemptLimiter limiter;
    private final Optional<VerificationMail> mail;
    private final Optional<VerificationSms> sms;
    private final ApplicationEventPublisher events;
    private final SecureRandom random = new SecureRandom();

    void issueInitial(Account account, String lang) {
        if (account.getEmail() != null) {
            issueEmail(account, lang);
        }
        if (account.getMobileNumber() != null && sms.isPresent()) {
            issuePhone(account);
        }
    }

    @Transactional
    public void resendEmail(String raw, String ip, String lang) {
        String email = CommonUtils.email(raw, lang);
        limitRequests("email", email, ip, lang);
        requireMail(lang);
        accounts.findByEmail(email).filter(account -> account.getEmailVerifiedAt() == null)
                .ifPresent(account -> issueEmail(account, lang));
    }

    @Transactional
    public void resendPhone(String countryCode, String raw, String ip, String lang) {
        String phone = CommonUtils.phone(countryCode, raw, lang);
        limitRequests("sms", phone, ip, lang);
        accounts.findByMobileNumber(phone).filter(account -> account.getPhoneVerifiedAt() == null)
                .ifPresent(this::issuePhone);
    }

    private VerificationMail requireMail(String lang) {
        return mail.orElseThrow(() -> new ApplicationException(HttpStatus.SERVICE_UNAVAILABLE,
                ErrorCode.ERROR_MAIL_UNAVAILABLE, lang));
    }

    private void issueEmail(Account account, String lang) {
        VerificationMail sender = requireMail(lang);
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        account.setEmailTokenHash(hash(token));
        account.setEmailExpiresAt(Instant.now().plus(Duration.ofHours(24)));
        events.publishEvent(new Delivery(() -> sender.sendEmailVerification(account.getEmail(), token)));
    }

    private void issuePhone(Account account) {
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        account.setPhoneCodeHash(hash(account.getId() + ":" + code));
        account.setPhoneExpiresAt(Instant.now().plus(Duration.ofMinutes(10)));
        account.setFailedAttempts(0);
        events.publishEvent(new Delivery(() -> sms.orElseThrow().sendCode(account.getMobileNumber(), code)));
    }

    private record Delivery(Runnable send) {}

    @TransactionalEventListener
    void deliver(Delivery delivery) {
        try {
            delivery.send().run();
        } catch (RuntimeException ex) {
            log.warn("Verification delivery failed. A resend can be requested.");
        }
    }

    @Transactional
    public void verifyEmail(String token, String lang) {
        Account account = accounts.findByEmailTokenHash(hash(token))
                .filter(member -> member.getEmailExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new ApplicationException(BAD_REQUEST, ErrorCode.ERROR_INVALID_OR_EXPIRED_LINK, lang));
        account.setEmailVerifiedAt(Instant.now());
        account.setEmailTokenHash(null);
        account.setEmailExpiresAt(null);
    }

    @Transactional(noRollbackFor = ApplicationException.class)
    public void verifyPhone(String countryCode, String raw, String code, String ip, String lang) {
        String phone = CommonUtils.phone(countryCode, raw, lang);
        limiter.check("sms-check:ip:" + ip, 20, Duration.ofMinutes(15), lang);
        Account account = accounts.findByMobileNumber(phone).orElse(null);
        if (account == null || account.getPhoneCodeHash() == null) {
            throw invalidCode(lang);
        }
        if (!account.getPhoneExpiresAt().isAfter(Instant.now())) {
            revokeCode(account);
            throw invalidCode(lang);
        }
        if (!MessageDigest.isEqual(account.getPhoneCodeHash().getBytes(StandardCharsets.UTF_8),
                hash(account.getId() + ":" + code).getBytes(StandardCharsets.UTF_8))) {
            account.setFailedAttempts(account.getFailedAttempts() + 1);
            if (account.getFailedAttempts() >= 5) {
                revokeCode(account);
            }
            throw invalidCode(lang);
        }
        revokeCode(account);
        account.setPhoneVerifiedAt(Instant.now());
    }

    private void revokeCode(Account account) {
        account.setPhoneCodeHash(null);
        account.setPhoneExpiresAt(null);
    }

    private ApplicationException invalidCode(String lang) {
        return new ApplicationException(BAD_REQUEST, ErrorCode.ERROR_INVALID_OR_EXPIRED_CODE, lang);
    }

    private void limitRequests(String channel, String contact, String ip, String lang) {
        limiter.check(channel + ":ip:" + ip, 10, Duration.ofHours(1), lang);
        limiter.check(channel + ":contact:" + contact, 3, Duration.ofHours(1), lang);
    }

    private static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
