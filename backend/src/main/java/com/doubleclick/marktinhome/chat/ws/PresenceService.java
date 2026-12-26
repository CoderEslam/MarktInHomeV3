package com.doubleclick.marktinhome.chat.ws;

import com.doubleclick.marktinhome.chat.ConversationRepository;
import com.doubleclick.marktinhome.common.Timestamps;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * users.status follows the registry: ONLINE while a user has at least one socket, OFFLINE (with last_seen_at)
 * after the last one closes. Each change is broadcast to everyone who has a conversation with that user.
 * <p>
 * Updates run one at a time on a single worker and read the registry's current state rather than trusting the
 * order of connect and close callbacks, so a fast reconnect can never leave the stored status wrong. A user has
 * at most one pending update, so the queue is bounded by the number of users.
 */
@Service
public class PresenceService {

    private static final Logger log = LoggerFactory.getLogger(PresenceService.class);

    public record PresenceFrame(String type, long userId, boolean online, String lastSeenAt) {
    }

    private final JdbcTemplate jdbc;
    private final ConversationRepository conversations;
    private final ChatSocketRegistry registry;
    private final Set<Long> pending = ConcurrentHashMap.newKeySet();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "presence");
        t.setDaemon(true);
        return t;
    });

    public PresenceService(JdbcTemplate jdbc, ConversationRepository conversations, ChatSocketRegistry registry) {
        this.jdbc = jdbc;
        this.conversations = conversations;
        this.registry = registry;
        registry.onPresenceChange(this::schedule);
    }

    /**
     * Sockets don't survive a restart; runs before the web server accepts any. Whoever was still ONLINE was last
     * seen around now (the old last_seen_at is from an earlier disconnect).
     */
    @PostConstruct
    void everyoneOfflineAtStartup() {
        int n = jdbc.update(
                "update users set status = 'OFFLINE', last_seen_at = utc_timestamp(6) where status = 'ONLINE'");
        if (n > 0) log.info("Presence reset: {} users set OFFLINE at startup", n);
    }

    @PreDestroy
    void stop() throws InterruptedException {
        worker.shutdownNow();
        worker.awaitTermination(2, TimeUnit.SECONDS);
    }

    void schedule(long userId) {
        if (!pending.add(userId)) return;
        try {
            worker.execute(() -> {
                pending.remove(userId);
                sync(userId);
            });
        } catch (RejectedExecutionException e) {
            pending.remove(userId); // shutting down; the startup reset covers it
        }
    }

    private void sync(long userId) {
        try {
            boolean online = registry.isOnline(userId);
            Instant now = Timestamps.now();
            // last_seen_at holds UTC wall-clock time, so bind it as UTC whatever the JVM's zone is.
            int changed = online
                    ? jdbc.update("update users set status = 'ONLINE' where id = ? and status <> 'ONLINE'", userId)
                    : jdbc.update("update users set status = 'OFFLINE', last_seen_at = ? "
                    + "where id = ? and status <> 'OFFLINE'", LocalDateTime.ofInstant(now, ZoneOffset.UTC), userId);
            if (changed == 0) return;
            PresenceFrame frame = new PresenceFrame("presence", userId, online, online ? null : Timestamps.format(now));
            for (long partner : conversations.findPartnerIds(userId)) {
                registry.sendTo(partner, frame);
            }
        } catch (Exception e) {
            log.warn("Presence update for user {} failed: {}", userId, e.getClass().getSimpleName());
        }
    }
}
