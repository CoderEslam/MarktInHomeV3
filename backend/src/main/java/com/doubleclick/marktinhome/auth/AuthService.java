package com.doubleclick.marktinhome.auth;

import com.doubleclick.marktinhome.auth.dto.*;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.security.TokenService;
import com.doubleclick.marktinhome.user.Role;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserDto;
import com.doubleclick.marktinhome.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private static final long EXPIRES_IN = TokenService.LIFETIME.toSeconds();
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(15);
    private static final int MAX_ATTEMPTS = 5;
    private static final String BAD_CODE = "The code is invalid or has expired.";

    private final UserRepository users;
    private final PasswordResetCodeRepository codes;
    private final TokenService tokens;
    private final PasswordEncoder encoder;
    private final ResetCodeSender sender;
    private final Set<String> adminEmails;
    private final TransactionTemplate tx;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository users, PasswordResetCodeRepository codes, TokenService tokens,
                       PasswordEncoder encoder, ResetCodeSender sender, PlatformTransactionManager txManager,
                       @Value("${app.admin-emails:}") String adminEmails) {
        this.users = users;
        this.codes = codes;
        this.tokens = tokens;
        this.encoder = encoder;
        this.sender = sender;
        this.tx = new TransactionTemplate(txManager);
        this.adminEmails = Arrays.stream(adminEmails.split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT)).filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void promoteConfiguredAdmins() {
        if (adminEmails.isEmpty()) {
            return;
        }
        users.findNonAdminsByLowerEmails(List.copyOf(adminEmails)).forEach(u -> u.setRole(Role.ADMIN));
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw duplicate();
        }
        User u = new User();
        u.setName(req.name().trim());
        u.setEmail(email);
        u.setPhone(req.phone());
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRole(adminEmails.contains(email) ? Role.ADMIN : Role.USER);
        try {
            u = users.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            if (isEmailConflict(e)) {
                throw duplicate();
            }
            throw e;
        }
        return respond(u, null);
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        User u = users.findByEmailIgnoreCase(normalize(req.email())).orElse(null);
        if (u == null || u.getPasswordHash() == null || !encoder.matches(req.password(), u.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.");
        }
        return respond(u, req.deviceName());
    }

    @Transactional
    public void forgotPassword(String rawEmail) {
        String email = normalize(rawEmail);
        users.findByEmailIgnoreCase(email).ifPresent(u -> {
            codes.invalidateAll(u.getId(), Instant.now());
            String code = String.format("%06d", random.nextInt(1_000_000));
            codes.save(new PasswordResetCode(u.getId(), encoder.encode(code), Instant.now().plus(CODE_LIFETIME)));
            sender.send(email, code);
        });
    }

    /** Not @Transactional: the attempt counter must commit even when the request ends in a 422. */
    public void resetPassword(ResetPasswordRequest req) {
        Boolean ok = tx.execute(status -> applyReset(req));
        if (!Boolean.TRUE.equals(ok)) {
            throw ApiException.unprocessable("code", BAD_CODE);
        }
    }

    private boolean applyReset(ResetPasswordRequest req) {
        User u = users.findByEmailIgnoreCase(normalize(req.email())).orElse(null);
        if (u == null) {
            return false;
        }
        Instant now = Instant.now();
        PasswordResetCode c = codes.findFirstByUserIdAndUsedAtIsNullOrderByIdDesc(u.getId()).orElse(null);
        if (c == null || !c.getExpiresAt().isAfter(now) || c.getAttempts() >= MAX_ATTEMPTS) {
            return false;
        }
        if (!encoder.matches(req.code(), c.getCodeHash())) {
            c.setAttempts(c.getAttempts() + 1);
            if (c.getAttempts() >= MAX_ATTEMPTS) {
                c.setUsedAt(now);
            }
            return false;
        }
        c.setUsedAt(now);
        u.setPasswordHash(encoder.encode(req.password()));
        tokens.revokeAll(u.getId());
        return true;
    }

    private AuthResponse respond(User u, String deviceName) {
        return new AuthResponse(tokens.issue(u, deviceName), "Bearer", EXPIRES_IN, UserDto.of(u));
    }

    private static boolean isEmailConflict(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t.getMessage() != null && t.getMessage().contains("uq_users_email_lower")) {
                return true;
            }
        }
        return false;
    }

    private static ApiException duplicate() {
        return ApiException.unprocessable("email", "This email is already registered.");
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
