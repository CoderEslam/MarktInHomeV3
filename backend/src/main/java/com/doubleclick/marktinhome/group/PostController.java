package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.common.Paging;
import com.doubleclick.marktinhome.group.dto.PostDto;
import com.doubleclick.marktinhome.group.dto.PostRequest;
import com.doubleclick.marktinhome.group.dto.ReactionRequest;
import com.doubleclick.marktinhome.group.dto.ReactionSummaryDto;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class PostController {

    private final PostService posts;
    private final ReactionService reactions;

    public PostController(PostService posts, ReactionService reactions) {
        this.posts = posts;
        this.reactions = reactions;
    }

    @GetMapping("/groups/{id}/posts")
    public ApiResponse<List<PostDto>> feed(@AuthenticationPrincipal CurrentUser me, @PathVariable String id,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(posts.feed(me.id(), id, Paging.of(page, perPage)));
    }

    @PostMapping("/groups/{id}/posts")
    public ApiResponse<PostDto> create(@AuthenticationPrincipal CurrentUser me, @PathVariable String id,
                                       @Valid @RequestBody PostRequest req) {
        return ApiResponse.ok(posts.create(me.id(), id, req));
    }

    @GetMapping("/posts/{id}")
    public ApiResponse<PostDto> get(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        return ApiResponse.ok(posts.get(me.id(), id));
    }

    @PutMapping("/posts/{id}")
    public ApiResponse<PostDto> update(@AuthenticationPrincipal CurrentUser me, @PathVariable long id,
                                       @Valid @RequestBody PostRequest req) {
        return ApiResponse.ok(posts.update(me.id(), id, req));
    }

    @DeleteMapping("/posts/{id}")
    public ApiResponse<Object> delete(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        posts.delete(me.id(), id);
        return ApiResponse.ok(null);
    }

    @PutMapping("/posts/{id}/reaction")
    public ApiResponse<ReactionSummaryDto> react(@AuthenticationPrincipal CurrentUser me, @PathVariable long id,
                                                 @Valid @RequestBody ReactionRequest req) {
        return ApiResponse.ok(reactions.react(me.id(), id, req.reaction()));
    }

    @DeleteMapping("/posts/{id}/reaction")
    public ApiResponse<ReactionSummaryDto> unreact(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        return ApiResponse.ok(reactions.remove(me.id(), id));
    }
}
