package com.doubleclick.marktinhome.chat.ws;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The startup reset: sockets don't survive a restart, so whoever was ONLINE was last seen around now. */
class PresenceStartupIT extends ApiTestBase {

    @Autowired PresenceService presence;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;

    @Test
    void userOnlineBeforeTheResetGetsARecentLastSeen() throws Exception {
        register("a@x.com");
        register("b@x.com");
        long aId = users.findByEmailIgnoreCase("a@x.com").orElseThrow().getId();
        long bId = users.findByEmailIgnoreCase("b@x.com").orElseThrow().getId();
        // last_seen_at holds UTC wall-clock time: write and read it as UTC LocalDateTime, whatever the JVM's zone.
        Instant weekAgo = Instant.now().minus(Duration.ofDays(7)).truncatedTo(ChronoUnit.MICROS);
        LocalDateTime weekAgoUtc = LocalDateTime.ofInstant(weekAgo, ZoneOffset.UTC);
        jdbc.update("update users set status = 'ONLINE', last_seen_at = ? where id = ?", weekAgoUtc, aId);
        jdbc.update("update users set status = 'OFFLINE', last_seen_at = ? where id = ?", weekAgoUtc, bId);

        presence.everyoneOfflineAtStartup();

        assertEquals("OFFLINE", jdbc.queryForObject("select status from users where id = ?", String.class, aId));
        Instant seen = lastSeen(aId);
        assertNotNull(seen);
        assertTrue(Duration.between(seen, Instant.now()).abs().toSeconds() < 60, String.valueOf(seen));
        // Someone already OFFLINE keeps the time they were really last seen.
        Instant bSeen = lastSeen(bId);
        assertTrue(Duration.between(bSeen, weekAgo).abs().toSeconds() < 1, String.valueOf(bSeen));
    }

    private Instant lastSeen(long userId) {
        LocalDateTime utc = jdbc.queryForObject("select last_seen_at from users where id = ?", LocalDateTime.class, userId);
        return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
    }
}
