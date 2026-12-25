package com.doubleclick.marktinhome.catalog.dto;

import java.util.List;

public record ParentCategoryDto(long id, String name, String imageUrl, int sortOrder, List<ChildCategoryDto> children) {
}
