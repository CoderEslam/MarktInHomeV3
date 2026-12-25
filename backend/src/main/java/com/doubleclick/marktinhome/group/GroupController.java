package com.doubleclick.marktinhome.group;

import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.common.Paging;
import com.doubleclick.marktinhome.group.dto.GroupDto;
import com.doubleclick.marktinhome.group.dto.GroupRequest;
import com.doubleclick.marktinhome.group.dto.GroupSummaryDto;
import com.doubleclick.marktinhome.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/groups")
public class GroupController {

    private final GroupService groups;

    public GroupController(GroupService groups) {
        this.groups = groups;
    }

    @GetMapping
    public ApiResponse<List<GroupSummaryDto>> list(@RequestParam(required = false) String query,
                                                   @RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "20") int perPage) {
        return ApiResponse.page(groups.list(query, Paging.of(page, perPage)));
    }

    @PostMapping
    public ApiResponse<GroupDto> create(@AuthenticationPrincipal CurrentUser me,
                                        @Valid @RequestBody GroupRequest req) {
        return ApiResponse.ok(groups.create(me.id(), req));
    }

    @GetMapping("/{id}")
    public ApiResponse<GroupDto> get(@AuthenticationPrincipal CurrentUser me, @PathVariable String id) {
        return ApiResponse.ok(groups.get(me.id(), id));
    }

    @PutMapping("/{id}")
    public ApiResponse<GroupDto> update(@AuthenticationPrincipal CurrentUser me, @PathVariable String id,
                                        @Valid @RequestBody GroupRequest req) {
        return ApiResponse.ok(groups.update(me.id(), id, req));
    }
}
