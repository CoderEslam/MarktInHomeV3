package com.doubleclick.marktinhome.catalog.dto;

import java.math.BigDecimal;

public record RatingDto(BigDecimal avgRating, int ratingCount, int myRating) {
}
