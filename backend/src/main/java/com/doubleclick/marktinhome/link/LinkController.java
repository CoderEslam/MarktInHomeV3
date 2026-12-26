package com.doubleclick.marktinhome.link;

import com.doubleclick.marktinhome.common.ApiResponse;
import com.doubleclick.marktinhome.link.dto.LinkDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/links")
public class LinkController {

    private final LinkService links;

    public LinkController(LinkService links) {
        this.links = links;
    }

    @GetMapping("/{kind}/{key}")
    public ApiResponse<LinkDto> resolve(@PathVariable String kind, @PathVariable String key) {
        return ApiResponse.ok(links.resolve(kind, key));
    }
}
