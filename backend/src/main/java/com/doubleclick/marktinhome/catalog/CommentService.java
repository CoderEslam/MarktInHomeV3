package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.CommentDto;
import com.doubleclick.marktinhome.catalog.dto.UserRef;
import com.doubleclick.marktinhome.common.Timestamps;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CommentService {

    private final ProductService products;
    private final ProductCommentRepository comments;
    private final UserRepository users;

    public CommentService(ProductService products, ProductCommentRepository comments, UserRepository users) {
        this.products = products;
        this.comments = comments;
        this.users = users;
    }

    /** Newest first; authors come from one IN query. */
    @Transactional(readOnly = true)
    public Page<CommentDto> list(String idOrLegacy, Pageable pageable) {
        Product p = products.find(idOrLegacy);
        Page<ProductComment> page = comments.findByProductIdOrderByCreatedAtDescIdDesc(p.getId(), pageable);
        Set<Long> userIds = new HashSet<>();
        page.forEach(c -> userIds.add(c.getUserId()));
        Map<Long, User> byId = users.findAllById(userIds).stream().collect(Collectors.toMap(User::getId, u -> u));
        return page.map(c -> toDto(c, byId.get(c.getUserId())));
    }

    @Transactional
    public CommentDto add(String idOrLegacy, long userId, String body) {
        Product p = products.find(idOrLegacy);
        ProductComment c = new ProductComment();
        c.setProductId(p.getId());
        c.setUserId(userId);
        c.setBody(body.strip());
        comments.saveAndFlush(c);
        return toDto(c, users.findById(userId).orElse(null));
    }

    private static CommentDto toDto(ProductComment c, User u) {
        UserRef ref = u == null ? null : new UserRef(u.getId(), u.getName(), u.getImageUrl());
        return new CommentDto(c.getId(), c.getBody(), Timestamps.format(c.getCreatedAt()), ref);
    }
}
