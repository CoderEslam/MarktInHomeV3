package com.doubleclick.marktinhome.catalog.dto;

import java.util.List;

public record HomeDto(List<ParentCategoryDto> categories, List<AdDto> ads, List<ProductSummaryDto> topDeals,
                      List<TrademarkDto> trademarks, List<String> recentSearches, List<HomeSectionDto> sections) {
}
