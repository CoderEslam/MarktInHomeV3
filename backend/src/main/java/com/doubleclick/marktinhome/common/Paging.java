package com.doubleclick.marktinhome.common;

import org.springframework.data.domain.PageRequest;

public final class Paging {

    public static final int MAX_PER_PAGE = 50;

    private Paging() {
    }

    /** 1-based page in, 0-based PageRequest out; perPage clamped to 1..50. */
    public static PageRequest of(int page, int perPage) {
        return PageRequest.of(Math.max(page, 1) - 1, Math.min(Math.max(perPage, 1), MAX_PER_PAGE));
    }
}
