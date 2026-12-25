package com.doubleclick.marktinhome.chat;

import com.doubleclick.marktinhome.chat.dto.ChatUserDto;
import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.common.Paging;
import com.doubleclick.marktinhome.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** People to chat with; the caller's own profile stays at /api/v1/me. */
@RestController
@RequestMapping("/api/v1/users")
public class ChatUserController {

    private final ChatService chat;

    public ChatUserController(ChatService chat) {
        this.chat = chat;
    }

    @GetMapping
    public ApiResponse<List<ChatUserDto>> users(@AuthenticationPrincipal CurrentUser me,
                                                @RequestParam(required = false) String query,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(chat.users(me.id(), query, Paging.of(page, perPage)));
    }

    @GetMapping("/{id}")
    public ApiResponse<ChatUserDto> user(@PathVariable long id) {
        return ApiResponse.ok(chat.user(id));
    }
}
