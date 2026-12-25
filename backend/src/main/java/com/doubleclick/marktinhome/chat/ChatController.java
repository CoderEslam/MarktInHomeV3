package com.doubleclick.marktinhome.chat;

import com.doubleclick.marktinhome.chat.dto.*;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.common.Paging;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** {userId} in every conversation URL is the other participant. */
@RestController
@RequestMapping("/api/v1")
public class ChatController {

    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    @GetMapping("/conversations")
    public ApiResponse<List<ConversationDto>> conversations(@AuthenticationPrincipal CurrentUser me,
                                                            @RequestParam(defaultValue = "1") int page,
                                                            @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(chat.conversations(me.id(), Paging.of(page, perPage)));
    }

    @GetMapping("/conversations/unread-count")
    public ApiResponse<UnreadDto> unreadCount(@AuthenticationPrincipal CurrentUser me) {
        return ApiResponse.ok(chat.unread(me.id()));
    }

    @GetMapping("/conversations/{userId}/messages")
    public ApiResponse<MessagePageDto> messages(@AuthenticationPrincipal CurrentUser me, @PathVariable long userId,
                                                @RequestParam(required = false) Long before,
                                                @RequestParam(required = false) Long after,
                                                @RequestParam(defaultValue = "30") int limit) {
        return ApiResponse.ok(chat.history(me.id(), userId, before, after, limit));
    }

    @PostMapping("/conversations/{userId}/messages")
    public ApiResponse<MessageDto> send(@AuthenticationPrincipal CurrentUser me, @PathVariable long userId,
                                        @Valid @RequestBody SendMessageRequest req) {
        return ApiResponse.ok(chat.send(me.id(), userId, req));
    }

    @PostMapping("/conversations/{userId}/read")
    public ApiResponse<Object> read(@AuthenticationPrincipal CurrentUser me, @PathVariable long userId,
                                    @Valid @RequestBody ReadRequest req) {
        chat.read(me.id(), userId, req.lastMessageId());
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/messages/{id}")
    public ApiResponse<Object> delete(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        chat.delete(me.id(), id);
        return ApiResponse.ok(null);
    }
}
