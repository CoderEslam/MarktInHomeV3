package com.doubleclick.marktinhome.dev;

import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.group.*;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Optional;

/** Adds two demo groups with posts, comments and reactions to a dev database that has none. */
@Component
@Profile("dev & !import")
@Order(2)
public class DevGroupSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevGroupSeeder.class);

    private final UserRepository users;
    private final GroupRepository groups;
    private final PostRepository posts;
    private final PostMediaRepository media;
    private final PostCommentRepository comments;
    private final PostReactionRepository reactions;
    private final TransactionTemplate tx;

    public DevGroupSeeder(UserRepository users, GroupRepository groups, PostRepository posts,
                          PostMediaRepository media, PostCommentRepository comments,
                          PostReactionRepository reactions, TransactionTemplate tx) {
        this.users = users;
        this.groups = groups;
        this.posts = posts;
        this.media = media;
        this.comments = comments;
        this.reactions = reactions;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (groups.count() > 0) {
                return;
            }
            Optional<User> admin = users.findByEmailIgnoreCase("admin@marktinhome.local");
            Optional<User> seller = users.findByEmailIgnoreCase("seller@marktinhome.local");
            if (admin.isEmpty() || seller.isEmpty()) {
                log.info("Dev groups not seeded: the admin or seller demo user is missing.");
                return;
            }
            tx.executeWithoutResult(s -> seed(admin.get(), seller.get()));
        } catch (RuntimeException e) {
            log.warn("Dev groups could not be seeded: {}", e.toString());
        }
    }

    private void seed(User admin, User seller) {
        Instant base = Timestamps.now().minusSeconds(3600);
        int[] counts = new int[4]; // groups, posts, comments, reactions
        String[] names = {"Cairo Sellers", "Deals and Finds"};
        String[] details = {"Cairo sellers swap tips, photos and leads.", "Share the best deals and finds you spot."};
        User[] owners = {seller, admin};
        User[] others = {admin, seller};
        for (int n = 0; n < 2; n++) {
            Group g = groups.save(new Group(owners[n].getId(), names[n], details[n],
                    "https://picsum.photos/seed/mihg" + (2 * n + 1) + "/300/300",
                    "https://picsum.photos/seed/mihg" + (2 * n + 2) + "/900/300", base));
            counts[0]++;
            Post first = null;
            for (int k = 0; k < 3; k++) {
                User author = k == 1 ? others[n] : owners[n];
                String body = switch (k) {
                    case 0 -> "Welcome to " + names[n] + "! Say hello and share what you sell.";
                    case 1 -> null;
                    default -> "Look what arrived today.";
                };
                Post p = posts.save(new Post(g.getId(), author.getId(), body, base.plusSeconds(60L * (k + 1))));
                counts[1]++;
                int images = k == 1 ? 3 : k == 2 ? 1 : 0;
                for (int i = 0; i < images; i++) {
                    media.save(new PostMedia(p.getId(), "https://picsum.photos/seed/mih-g" + n + "p" + k + "i" + i
                            + "/800/600", PostMediaType.IMAGE, i));
                }
                if (k == 0) {
                    first = p;
                }
                reactions.upsert(p.getId(), others[n].getId(), ReactionType.LIKE.name());
                reactions.upsert(p.getId(), owners[n].getId(), k == 1 ? ReactionType.LOVE.name() : ReactionType.WOW.name());
                counts[3] += 2;
            }
            PostComment c1 = comments.save(new PostComment(first.getId(), others[n].getId(), null,
                    "Happy to be here!", base.plusSeconds(600)));
            comments.save(new PostComment(first.getId(), owners[n].getId(), null,
                    "Anyone selling electronics?", base.plusSeconds(660)));
            comments.save(new PostComment(first.getId(), owners[n].getId(), c1.getId(),
                    "Glad to have you.", base.plusSeconds(720)));
            counts[2] += 3;
        }
        log.info("Dev groups seeded: {} groups, {} posts, {} comments, {} reactions.",
                counts[0], counts[1], counts[2], counts[3]);
    }
}
