package com.doubleclick.marktinhome.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProductDetailDto(long id, String name, String descriptionHtml, BigDecimal price, BigDecimal lastPrice,
                               BigDecimal discount, String condition, List<String> images, List<ColorDto> colors,
                               List<String> sizes, String keywords, TrademarkDto trademark, NamedRef parentCategory,
                               NamedRef childCategory, UserRef seller, BigDecimal avgRating, int ratingCount,
                               Integer myRating, boolean isFavorite, String shareUrl) {
}
