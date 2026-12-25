package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.RatingDto;
import com.doubleclick.marktinhome.common.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class RatingService {

    private final ProductService products;
    private final ProductRatingRepository ratings;

    public RatingService(ProductService products, ProductRatingRepository ratings) {
        this.products = products;
        this.ratings = ratings;
    }

    /** Upserts the rating and recomputes the aggregates from the table under a product row lock. */
    @Transactional
    public RatingDto rate(String idOrLegacy, long userId, int stars) {
        Product p = products.find(idOrLegacy);
        if (p.getSellerId() != null && p.getSellerId() == userId) {
            throw ApiException.forbidden("You can't rate your own product.");
        }
        ratings.lockProduct(p.getId());
        ratings.upsert(p.getId(), userId, stars);
        ratings.recomputeAggregates(p.getId());
        Object[] row = ratings.aggregates(p.getId()).get(0);
        return new RatingDto(((BigDecimal) row[0]).setScale(2), ((Number) row[1]).intValue(), stars);
    }
}
