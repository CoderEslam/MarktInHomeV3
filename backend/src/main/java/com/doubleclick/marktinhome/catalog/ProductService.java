package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.*;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.SearchWords;
import com.doubleclick.marktinhome.user.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final EntityManager em;
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final ProductColorRepository colors;
    private final ProductSizeRepository sizes;
    private final TrademarkRepository trademarks;
    private final ChildCategoryRepository children;
    private final ParentCategoryRepository parents;
    private final UserRepository users;
    private final ProductRatingRepository ratings;
    private final FavoriteRepository favorites;

    public ProductService(EntityManager em, ProductRepository products, ProductImageRepository images,
                          ProductColorRepository colors, ProductSizeRepository sizes, TrademarkRepository trademarks,
                          ChildCategoryRepository children, ParentCategoryRepository parents, UserRepository users,
                          ProductRatingRepository ratings, FavoriteRepository favorites) {
        this.em = em;
        this.products = products;
        this.images = images;
        this.colors = colors;
        this.sizes = sizes;
        this.trademarks = trademarks;
        this.children = children;
        this.parents = parents;
        this.users = users;
        this.ratings = ratings;
        this.favorites = favorites;
    }

    /** Filtered, sorted page: one count, one id query, one product IN query, one first-image IN query. */
    public Page<ProductSummaryDto> search(ProductQuery q, Pageable pageable) {
        StringBuilder from = new StringBuilder(" from products p");
        StringBuilder where = new StringBuilder(" where p.deleted_at is null");
        Map<String, Object> params = new HashMap<>();
        if (q.parentCategoryId() != null) {
            from.append(" join child_categories c on c.id = p.child_category_id");
            where.append(" and c.parent_id = :parentId");
            params.put("parentId", q.parentCategoryId());
        }
        if (q.childCategoryId() != null) {
            where.append(" and p.child_category_id = :childId");
            params.put("childId", q.childCategoryId());
        }
        if (q.trademarkId() != null) {
            where.append(" and p.trademark_id = :trademarkId");
            params.put("trademarkId", q.trademarkId());
        }
        if (q.query() != null) {
            // Every word (at most 8) must appear in the name or the keywords; the _ci collation ignores case.
            List<String> words = SearchWords.of(q.query());
            for (int i = 0; i < words.size(); i++) {
                where.append(" and (p.name like :w").append(i).append(" escape '!' or p.keywords like :w")
                        .append(i).append(" escape '!')");
                params.put("w" + i, SearchWords.contains(words.get(i)));
            }
        }

        Query count = em.createNativeQuery("select count(*)" + from + where);
        params.forEach(count::setParameter);
        long total = ((Number) count.getSingleResult()).longValue();

        Query ids = em.createNativeQuery("select p.id" + from + where + " order by " + q.orderBy());
        params.forEach(ids::setParameter);
        ids.setFirstResult((int) pageable.getOffset());
        ids.setMaxResults(pageable.getPageSize());
        List<Long> orderedIds = ((List<?>) ids.getResultList()).stream().map(o -> ((Number) o).longValue()).toList();

        return new PageImpl<>(summaries(orderedIds), pageable, total);
    }

    /** Summaries in the order of the given ids; first images come from a single IN query. */
    public List<ProductSummaryDto> summaries(List<Long> orderedIds) {
        if (orderedIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Product> byId = products.findAllById(orderedIds).stream()
                .collect(Collectors.toMap(Product::getId, p -> p));
        return summariesOf(orderedIds.stream().map(byId::get).filter(Objects::nonNull).toList());
    }

    /** Like {@link #summaries} but skips soft-deleted products (cart and favorites). Orders use the unfiltered one. */
    public List<ProductSummaryDto> liveSummaries(List<Long> orderedIds) {
        if (orderedIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Product> byId = products.findAllById(orderedIds).stream()
                .filter(p -> p.getDeletedAt() == null)
                .collect(Collectors.toMap(Product::getId, p -> p));
        return summariesOf(orderedIds.stream().map(byId::get).filter(Objects::nonNull).toList());
    }

    public List<ProductSummaryDto> summariesOf(List<Product> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, String> firstImage = new HashMap<>();
        for (ProductImage i : images.findByProductIdInOrderByProductIdAscPositionAscIdAsc(
                list.stream().map(Product::getId).toList())) {
            firstImage.putIfAbsent(i.getProductId(), i.getUrl());
        }
        return list.stream().map(p -> summary(p, firstImage.get(p.getId()))).toList();
    }

    static ProductSummaryDto summary(Product p, String imageUrl) {
        return new ProductSummaryDto(p.getId(), p.getName(), p.getPrice(), p.getLastPrice(), p.getDiscount(),
                imageUrl, p.getAvgRating(), p.getRatingCount(), p.getCondition());
    }

    /** Numeric ids look up by id, anything else by legacy_id. */
    public Product find(String idOrLegacy) {
        Optional<Product> found;
        if (idOrLegacy.matches("\\d{1,18}")) {
            found = products.findById(Long.parseLong(idOrLegacy));
        } else {
            found = products.findByLegacyId(idOrLegacy);
        }
        return found.filter(p -> p.getDeletedAt() == null).orElseThrow(() -> ApiException.notFound("Product not found."));
    }

    public ProductDetailDto detail(String idOrLegacy, Long userId) {
        Product p = find(idOrLegacy);
        Integer myRating = null;
        boolean favorite = false;
        if (userId != null) {
            myRating = ratings.findStars(p.getId(), userId).map(Short::intValue).orElse(null);
            favorite = favorites.existsByUserIdAndProductId(userId, p.getId());
        }
        return buildDetail(p, myRating, favorite);
    }

    /** The single place a ProductDetailDto is assembled. */
    ProductDetailDto buildDetail(Product p, Integer myRating, boolean isFavorite) {
        List<String> imageUrls = images.findByProductIdInOrderByProductIdAscPositionAscIdAsc(List.of(p.getId()))
                .stream().map(ProductImage::getUrl).toList();
        List<ColorDto> colorDtos = colors.findByProductIdOrderByPositionAscIdAsc(p.getId()).stream()
                .map(c -> new ColorDto(c.getName(), c.getHex())).toList();
        List<String> sizeLabels = sizes.findByProductIdOrderByPositionAscIdAsc(p.getId()).stream()
                .map(ProductSize::getLabel).toList();
        TrademarkDto trademark = p.getTrademarkId() == null ? null
                : trademarks.findById(p.getTrademarkId())
                .map(t -> new TrademarkDto(t.getId(), t.getName(), t.getImageUrl())).orElse(null);
        ChildCategory child = children.findById(p.getChildCategoryId()).orElse(null);
        ParentCategory parent = child == null ? null : parents.findById(child.getParentId()).orElse(null);
        UserRef seller = users.findById(p.getSellerId())
                .map(u -> new UserRef(u.getId(), u.getName(), u.getImageUrl())).orElse(null);
        return new ProductDetailDto(p.getId(), p.getName(), p.getDescriptionHtml(), p.getPrice(), p.getLastPrice(),
                p.getDiscount(), p.getCondition(), imageUrls, colorDtos, sizeLabels, p.getKeywords(), trademark,
                parent == null ? null : new NamedRef(parent.getId(), parent.getName()),
                child == null ? null : new NamedRef(child.getId(), child.getName()),
                seller, p.getAvgRating(), p.getRatingCount(), myRating, isFavorite,
                "marktinhome://product/" + p.getId());
    }
}
