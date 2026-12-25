package com.doubleclick.marktinhome.common;

import org.springframework.data.domain.PageRequest;

public final class Paging {

    public static final int MAX_PER_PAGE = 50;

    private Paging() {
    }

    /** 1-based page in, 0-based PageRequest out; perPage clamped to 1..50. */
    public static PageRequest of(int page, int perPage) {
        int size = Math.min(Math.max(perPage, 1), MAX_PER_PAGE);
        int maxPage = Integer.MAX_VALUE / size; // keeps (page-1)*size within an int offset
        return PageRequest.of(Math.min(Math.max(page, 1), maxPage) - 1, size);
    }
}
