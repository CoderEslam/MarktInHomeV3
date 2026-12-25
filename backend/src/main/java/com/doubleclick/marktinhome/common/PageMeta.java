package com.doubleclick.marktinhome.common;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PageMeta(
        @JsonProperty("current_page") int currentPage,
        @JsonProperty("per_page") int perPage,
        long total,
        @JsonProperty("last_page") int lastPage) {
}
