package com.doubleclick.marktinhome.catalog.dto;

import java.util.List;

public record HomeSectionDto(NamedRef category, List<ProductSummaryDto> products) {
}
