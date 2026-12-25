package com.doubleclick.marktinhome.security;

/**
 * Published when tokens are revoked; listeners act after commit (live sockets signed in with them are closed).
 * tokenHash is the SHA-256 hex of one revoked token, or null when every token of the user was revoked.
 */
public record TokenRevokedEvent(String tokenHash, long userId) {
}
