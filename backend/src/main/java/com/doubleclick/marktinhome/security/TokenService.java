package com.doubleclick.marktinhome.security;

import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class TokenService {

    public static final Duration LIFETIME = Duration.ofDays(90);
    private static final Duration SLIDE_INTERVAL = Duration.ofMinutes(1);

    private final SecureRandom random = new SecureRandom();
    private final AccessTokenRepository tokens;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public TokenService(AccessTokenRepository tokens, UserRepository users, ApplicationEventPublisher events) {
        this.tokens = tokens;
        this.users = users;
        this.events = events;
    }

    @Transactional
    public String issue(User user, String deviceName) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new AccessToken(user.getId(), hash(raw), deviceName, Instant.now().plus(LIFETIME)));
        return raw;
    }

    @Transactional
    public Optional<User> authenticate(String raw) {
        Instant now = Instant.now();
        Optional<AccessToken> found = tokens.findActive(hash(raw), now);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        AccessToken t = found.get();
        if (t.getLastUsedAt() == null || t.getLastUsedAt().isBefore(now.minus(SLIDE_INTERVAL))) {
            t.setLastUsedAt(now);
            t.setExpiresAt(now.plus(LIFETIME));
        }
        return users.findById(t.getUserId());
    }

    /** Whether a token, given by its hash, is neither revoked nor expired. Does not slide the expiry. */
    @Transactional(readOnly = true)
    public boolean isActiveHash(String tokenHash) {
        return tokenHash != null && tokens.findActive(tokenHash, Instant.now()).isPresent();
    }

    /** Publishes {@link TokenRevokedEvent} when the token was still active. */
    @Transactional
    public void revoke(String raw) {
        String hash = hash(raw);
        Optional<Long> userId = tokens.findUserIdByTokenHash(hash);
        if (tokens.revoke(hash, Instant.now()) > 0 && userId.isPresent()) {
            events.publishEvent(new TokenRevokedEvent(hash, userId.get()));
        }
    }

    /** Always publishes {@link TokenRevokedEvent} with a null hash: every session of the user ends. */
    @Transactional
    public void revokeAll(long userId) {
        tokens.revokeAll(userId, Instant.now());
        events.publishEvent(new TokenRevokedEvent(null, userId));
    }

    /** SHA-256 hex, as stored in access_tokens.token_hash. */
    public static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
