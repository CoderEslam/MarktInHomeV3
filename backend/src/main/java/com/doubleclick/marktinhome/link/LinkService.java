package com.doubleclick.marktinhome.link;

import com.doubleclick.marktinhome.catalog.Product;
import com.doubleclick.marktinhome.catalog.ProductRepository;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.group.Group;
import com.doubleclick.marktinhome.group.GroupRepository;
import com.doubleclick.marktinhome.group.Post;
import com.doubleclick.marktinhome.group.PostRepository;
import com.doubleclick.marktinhome.link.dto.LinkDto;
import com.doubleclick.marktinhome.user.User;
import com.doubleclick.marktinhome.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

/** Turns an old or new share-link key into the numeric id the app uses. */
@Service
public class LinkService {

    private static final String NOT_FOUND = "This link doesn't point to anything in MarktInHome.";

    private final ProductRepository products;
    private final GroupRepository groups;
    private final PostRepository posts;
    private final UserRepository users;

    public LinkService(ProductRepository products, GroupRepository groups, PostRepository posts,
                       UserRepository users) {
        this.products = products;
        this.groups = groups;
        this.posts = posts;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public LinkDto resolve(String kind, String key) {
        String k = kind.toLowerCase(Locale.ROOT);
        boolean numeric = key.matches("[0-9]{1,18}");
        Optional<Long> id = switch (k) {
            case "product" -> (numeric ? products.findById(Long.parseLong(key)) : products.findByLegacyId(key))
                    .filter(p -> p.getDeletedAt() == null).map(Product::getId);
            case "group" -> (numeric ? groups.findById(Long.parseLong(key)) : groups.findByLegacyId(key))
                    .map(Group::getId);
            case "post" -> (numeric ? posts.findById(Long.parseLong(key)) : posts.findByLegacyId(key))
                    .map(Post::getId);
            case "user" -> (numeric ? users.findById(Long.parseLong(key)) : users.findByLegacyId(key))
                    .map(User::getId);
            default -> throw ApiException.unprocessable("kind", "Unknown link type.");
        };
        return new LinkDto(k, id.orElseThrow(() -> ApiException.notFound(NOT_FOUND)));
    }
}
