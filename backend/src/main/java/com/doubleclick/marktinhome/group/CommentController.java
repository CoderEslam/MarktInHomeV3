package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.common.Paging;
import com.doubleclick.marktinhome.group.dto.CommentLikeDto;
import com.doubleclick.marktinhome.group.dto.PostCommentDto;
import com.doubleclick.marktinhome.group.dto.PostCommentRequest;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController("postCommentController")
@RequestMapping("/api/v1")
public class CommentController {

    private final CommentService comments;

    public CommentController(CommentService comments) {
        this.comments = comments;
    }

    @GetMapping("/posts/{id}/comments")
    public ApiResponse<List<PostCommentDto>> list(@AuthenticationPrincipal CurrentUser me, @PathVariable long id,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(comments.list(me.id(), id, Paging.of(page, perPage)));
    }

    @GetMapping("/comments/{id}/replies")
    public ApiResponse<List<PostCommentDto>> replies(@AuthenticationPrincipal CurrentUser me, @PathVariable long id,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(comments.replies(me.id(), id, Paging.of(page, perPage)));
    }

    @PostMapping("/posts/{id}/comments")
    public ApiResponse<PostCommentDto> create(@AuthenticationPrincipal CurrentUser me, @PathVariable long id,
                                              @Valid @RequestBody PostCommentRequest req) {
        return ApiResponse.ok(comments.create(me.id(), id, req));
    }

    @DeleteMapping("/comments/{id}")
    public ApiResponse<Object> delete(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        comments.delete(me.id(), id);
        return ApiResponse.ok(null);
    }

    @PutMapping("/comments/{id}/like")
    public ApiResponse<CommentLikeDto> like(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        return ApiResponse.ok(comments.like(me.id(), id));
    }

    @DeleteMapping("/comments/{id}/like")
    public ApiResponse<CommentLikeDto> unlike(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        return ApiResponse.ok(comments.unlike(me.id(), id));
    }
}
