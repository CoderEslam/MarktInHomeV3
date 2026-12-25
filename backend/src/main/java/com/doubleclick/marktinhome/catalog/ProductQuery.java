package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.common.ApiException;

/** Validated filter + sort for the product list. */
public record ProductQuery(String query, Long parentCategoryId, Long childCategoryId, Long trademarkId, String sort) {

    public static final String NEWEST = "newest";
    public static final String TOP_DEALS = "top_deals";
    public static final String PRICE_ASC = "price_asc";
    public static final String PRICE_DESC = "price_desc";

    public static ProductQuery of(String query, Long parentCategoryId, Long childCategoryId, Long trademarkId,
                                  String sort) {
        String s = sort == null || sort.isBlank() ? NEWEST : sort;
        switch (s) {
            case NEWEST, TOP_DEALS, PRICE_ASC, PRICE_DESC -> { }
            default -> throw ApiException.unprocessable("sort", "The selected sort is invalid.");
        }
        String q = query == null || query.isBlank() ? null : query.trim();
        return new ProductQuery(q, parentCategoryId, childCategoryId, trademarkId, s);
    }

    String orderBy() {
        return switch (sort) {
            case TOP_DEALS -> "p.discount desc, p.created_at desc, p.id desc";
            case PRICE_ASC -> "p.price asc, p.id desc";
            case PRICE_DESC -> "p.price desc, p.id desc";
            default -> "p.created_at desc, p.id desc";
        };
    }
}
