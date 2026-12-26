package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.catalog.dto.UserRef;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.MediaRules;
import com.doubleclick.marktinhome.common.SearchWords;
import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.group.dto.GroupDto;
import com.doubleclick.marktinhome.group.dto.GroupRequest;
import com.doubleclick.marktinhome.group.dto.GroupSummaryDto;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class GroupService {

    private final EntityManager em;
    private final GroupRepository groups;
    private final UserRepository users;
    private final MediaRules media;

    public GroupService(EntityManager em, GroupRepository groups, UserRepository users, MediaRules media) {
        this.em = em;
        this.groups = groups;
        this.users = users;
        this.media = media;
    }

    @Transactional(readOnly = true)
    public Page<GroupSummaryDto> list(String query, Pageable pageable) {
        Page<Group> page = search(query, pageable);
        Map<Long, Integer> counts = new HashMap<>();
        if (page.hasContent()) {
            for (Object[] row : groups.postCounts(page.getContent().stream().map(Group::getId).toList())) {
                counts.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
            }
        }
        return page.map(g -> new GroupSummaryDto(g.getId(), g.getName(), g.getImageUrl(),
                counts.getOrDefault(g.getId(), 0)));
    }

    /**
     * Newest first; every word of the query (at most 8) must appear in the name. LIKE is case-insensitive through
     * the _ci collation, and SearchWords escapes %, _ and ! for ESCAPE '!'. A blank query lists every group.
     */
    private Page<Group> search(String query, Pageable pageable) {
        StringBuilder where = new StringBuilder(" from community_groups g where 1 = 1");
        Map<String, Object> params = new HashMap<>();
        List<String> words = SearchWords.of(query);
        for (int i = 0; i < words.size(); i++) {
            where.append(" and g.name like :w").append(i).append(" escape '!'");
            params.put("w" + i, SearchWords.contains(words.get(i)));
        }
        Query count = em.createNativeQuery("select count(*)" + where);
        Query rows = em.createNativeQuery("select g.*" + where + " order by g.created_at desc, g.id desc", Group.class);
        params.forEach(count::setParameter);
        params.forEach(rows::setParameter);
        long total = ((Number) count.getSingleResult()).longValue();
        rows.setFirstResult((int) pageable.getOffset());
        rows.setMaxResults(pageable.getPageSize());
        List<Group> found = ((List<?>) rows.getResultList()).stream().map(Group.class::cast).toList();
        return new PageImpl<>(found, pageable, total);
    }

    @Transactional(readOnly = true)
    public GroupDto get(long me, String idOrLegacy) {
        return toDto(me, find(idOrLegacy));
    }

    @Transactional
    public GroupDto create(long me, GroupRequest req) {
        media.requireOwnImage(req.imageUrl(), me, "imageUrl", null);
        media.requireOwnImage(req.coverUrl(), me, "coverUrl", null);
        Group g = groups.save(new Group(me, req.name().trim(), req.details().trim(), req.imageUrl(),
                req.coverUrl(), Timestamps.now()));
        return toDto(me, g);
    }

    @Transactional
    public GroupDto update(long me, String idOrLegacy, GroupRequest req) {
        Group g = find(idOrLegacy);
        if (g.getOwnerId() != me) {
            throw ApiException.forbidden("Only the group's owner can change it.");
        }
        media.requireOwnImage(req.imageUrl(), me, "imageUrl", g.getImageUrl());
        media.requireOwnImage(req.coverUrl(), me, "coverUrl", g.getCoverUrl());
        g.setName(req.name().trim());
        g.setDetails(req.details().trim());
        g.setImageUrl(req.imageUrl());
        g.setCoverUrl(req.coverUrl());
        return toDto(me, groups.save(g));
    }

    /** Numeric ids look up by id, anything else by legacy_id. */
    public Group find(String idOrLegacy) {
        Optional<Group> found = idOrLegacy.matches("\\d{1,18}")
                ? groups.findById(Long.parseLong(idOrLegacy))
                : groups.findByLegacyId(idOrLegacy);
        return found.orElseThrow(() -> ApiException.notFound("Group not found."));
    }

    public Group findById(long id) {
        return groups.findById(id).orElseThrow(() -> ApiException.notFound("Group not found."));
    }

    private GroupDto toDto(long me, Group g) {
        User o = users.findById(g.getOwnerId()).orElseThrow();
        return new GroupDto(g.getId(), g.getName(), g.getDetails(), g.getImageUrl(), g.getCoverUrl(),
                new UserRef(o.getId(), o.getName(), o.getImageUrl()), Timestamps.format(g.getCreatedAt()),
                (int) groups.postCount(g.getId()), g.getOwnerId() == me, "marktinhome://group/" + g.getId());
    }
}
