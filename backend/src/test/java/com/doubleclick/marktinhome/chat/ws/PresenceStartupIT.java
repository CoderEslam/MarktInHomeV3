package com.doubleclick.marktinhome.chat.ws;

import com.doubleclick.marktinhome.support.ApiTestBase;
import com.doubleclick.marktinhome.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.OffsetDateTime;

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
        OffsetDateTime weekAgo = OffsetDateTime.now().minusDays(7);
        jdbc.update("update users set status = 'ONLINE', last_seen_at = ? where id = ?", weekAgo, aId);
        jdbc.update("update users set status = 'OFFLINE', last_seen_at = ? where id = ?", weekAgo, bId);

        presence.everyoneOfflineAtStartup();

        assertEquals("OFFLINE", jdbc.queryForObject("select status from users where id = ?", String.class, aId));
        OffsetDateTime seen = jdbc.queryForObject("select last_seen_at from users where id = ?", OffsetDateTime.class, aId);
        assertNotNull(seen);
        assertTrue(Duration.between(seen, OffsetDateTime.now()).abs().toSeconds() < 60, String.valueOf(seen));
        // Someone already OFFLINE keeps the time they were really last seen.
        OffsetDateTime bSeen = jdbc.queryForObject("select last_seen_at from users where id = ?", OffsetDateTime.class, bId);
        assertTrue(Duration.between(bSeen, weekAgo).abs().toSeconds() < 1, String.valueOf(bSeen));
    }
}
