package com.doubleclick.marktinhome.story;

import com.doubleclick.marktinhome.catalog.dto.UserRef;
import com.doubleclick.marktinhome.chat.ConversationRepository;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.story.dto.CreateStoryRequest;
import com.doubleclick.marktinhome.story.dto.StoryDto;
import com.doubleclick.marktinhome.story.dto.StoryUserDto;
import com.doubleclick.marktinhome.upload.Upload;
import com.doubleclick.marktinhome.upload.UploadRepository;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class StoryService {

    private static final Duration LIFETIME = Duration.ofHours(24);

    private final StoryRepository stories;
    private final ConversationRepository conversations;
    private final UploadRepository uploads;
    private final UserRepository users;

    public StoryService(StoryRepository stories, ConversationRepository conversations,
                        UploadRepository uploads, UserRepository users) {
        this.stories = stories;
        this.conversations = conversations;
        this.uploads = uploads;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<StoryUserDto> feed(long me) {
        Set<Long> ids = new HashSet<>(conversations.findPartnerIds(me));
        ids.add(me);
        Map<Long, List<Story>> byUser = new HashMap<>();
        for (Story s : stories.findLive(ids, Timestamps.now())) {
            byUser.computeIfAbsent(s.getUserId(), k -> new ArrayList<>()).add(s);
        }
        if (byUser.isEmpty()) {
            return List.of();
        }
        Map<Long, User> owners = new HashMap<>();
        users.findAllById(byUser.keySet()).forEach(u -> owners.put(u.getId(), u));

        List<Map.Entry<Long, List<Story>>> order = new ArrayList<>(byUser.entrySet());
        order.sort(Comparator
                .comparing((Map.Entry<Long, List<Story>> e) -> e.getKey() == me ? 0 : 1)
                .thenComparing(e -> newest(e.getValue()), Comparator.reverseOrder()));
        List<StoryUserDto> out = new ArrayList<>();
        for (Map.Entry<Long, List<Story>> e : order) {
            User u = owners.get(e.getKey());
            if (u == null) {
                continue;
            }
            out.add(new StoryUserDto(new UserRef(u.getId(), u.getName(), u.getImageUrl()), e.getKey() == me,
                    e.getValue().stream().map(StoryService::toDto).toList()));
        }
        return out;
    }

    @Transactional
    public StoryDto create(long me, CreateStoryRequest req) {
        Upload up = uploads.findByUrlAndOwnerId(req.imageUrl(), me).orElse(null);
        if (up == null || up.getContentType() == null || !up.getContentType().startsWith("image/")) {
            throw ApiException.unprocessable("imageUrl", "Upload the image first.");
        }
        Instant now = Timestamps.now();
        return toDto(stories.save(new Story(me, req.imageUrl(), now, now.plus(LIFETIME))));
    }

    @Transactional
    public void delete(long me, long id) {
        Story s = stories.findById(id).filter(x -> x.getUserId() == me)
                .orElseThrow(() -> ApiException.notFound("Story not found."));
        stories.delete(s);
    }

    @Transactional
    public int deleteExpired() {
        return stories.deleteExpired(Timestamps.now());
    }

    private static Instant newest(List<Story> list) {
        return list.get(list.size() - 1).getCreatedAt();
    }

    private static StoryDto toDto(Story s) {
        return new StoryDto(s.getId(), s.getImageUrl(), Timestamps.format(s.getCreatedAt()),
                Timestamps.format(s.getExpiresAt()));
    }
}
