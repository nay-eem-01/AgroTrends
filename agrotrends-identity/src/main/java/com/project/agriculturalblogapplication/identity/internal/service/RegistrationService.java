package com.project.agriculturalblogapplication.identity.internal.service;

import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import com.project.agriculturalblogapplication.identity.api.VerificationSms;
import com.project.agriculturalblogapplication.identity.internal.entities.Account;
import com.project.agriculturalblogapplication.identity.internal.model.SignUpRequest;
import com.project.agriculturalblogapplication.identity.internal.model.UserResponse;
import com.project.agriculturalblogapplication.identity.internal.repositories.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.sql.SQLException;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final VerificationService verification;
    private final AttemptLimiter limiter;
    private final Optional<VerificationSms> sms;

    @Transactional
    public UserResponse signUp(SignUpRequest request, String lang, String clientIp) {
        String email = StringUtils.hasText(request.getEmail()) ? CommonUtils.email(request.getEmail(), lang) : null;
        String phone = StringUtils.hasText(request.getMobileNumber())
                ? CommonUtils.phone(request.getCountryCode(), request.getMobileNumber(), lang) : null;
        if (email == null && (phone == null || sms.isEmpty())) {
            throw new ApplicationException(BAD_REQUEST, ErrorCode.ERROR_EMAIL_IS_REQUIRED, lang);
        }
        String invalid = CommonUtils.getInvalidPasswordMessage(request.getPassword());
        if (invalid != null) {
            throw new ApplicationException(BAD_REQUEST, invalid, lang);
        }
        limiter.check("sign-up:ip:" + clientIp, 10, Duration.ofHours(1), lang);
        if (email != null && accounts.existsByEmail(email)) {
            throw new ApplicationException(BAD_REQUEST, ErrorCode.ERROR_USER_ALREADY_EXISTS_WITH_EMAIL, lang);
        }
        if (phone != null && accounts.existsByMobileNumber(phone)) {
            throw new ApplicationException(BAD_REQUEST, ErrorCode.ERROR_MOBILE_NUMBER_ALREADY_EXISTS, lang);
        }

        Account account = new Account();
        account.setName(request.getName().strip());
        account.setPreferredLang("bn".equals(lang) ? "bn" : "en");
        account.setEmail(email);
        account.setMobileNumber(phone);
        account.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        account.getRoles().add("USER");
        try {
            accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw new ApplicationException(BAD_REQUEST, ErrorCode.ERROR_CONTACT_EXISTS, lang);
            }
            throw ex;
        }
        verification.issueInitial(account, lang);
        return new UserResponse(account.getId(), account.getName(), email, phone, Set.copyOf(account.getRoles()),
                false, account.getCreationDate(), account.getId(), true, false, false);
    }
}
