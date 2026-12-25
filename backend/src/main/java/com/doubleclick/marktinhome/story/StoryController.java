package com.doubleclick.marktinhome.story;

import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.story.dto.CreateStoryRequest;
import com.doubleclick.marktinhome.story.dto.StoryDto;
import com.doubleclick.marktinhome.story.dto.StoryUserDto;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/stories")
public class StoryController {

    private final StoryService stories;

    public StoryController(StoryService stories) {
        this.stories = stories;
    }

    @GetMapping
    public ApiResponse<List<StoryUserDto>> feed(@AuthenticationPrincipal CurrentUser me) {
        return ApiResponse.ok(stories.feed(me.id()));
    }

    @PostMapping
    public ApiResponse<StoryDto> create(@AuthenticationPrincipal CurrentUser me,
                                        @Valid @RequestBody CreateStoryRequest req) {
        return ApiResponse.ok(stories.create(me.id(), req));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Object> delete(@AuthenticationPrincipal CurrentUser me, @PathVariable long id) {
        stories.delete(me.id(), id);
        return ApiResponse.ok(null);
    }
}
