package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.cart.CartItemRepository;
import com.doubleclick.marktinhome.catalog.dto.*;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.MediaRules;
import com.doubleclick.marktinhome.common.Timestamps;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class SellerProductService {

    private static final Set<String> CONDITIONS = Set.of("NEW", "USED");

    private final ProductRepository products;
    private final ProductImageRepository images;
    private final ProductColorRepository colors;
    private final ProductSizeRepository sizes;
    private final ChildCategoryRepository children;
    private final TrademarkRepository trademarks;
    private final CartItemRepository cartItems;
    private final FavoriteRepository favorites;
    private final ProductService productService;
    private final MediaRules media;

    public SellerProductService(ProductRepository products, ProductImageRepository images,
                                ProductColorRepository colors, ProductSizeRepository sizes,
                                ChildCategoryRepository children, TrademarkRepository trademarks,
                                CartItemRepository cartItems, FavoriteRepository favorites,
                                ProductService productService, MediaRules media) {
        this.products = products;
        this.images = images;
        this.colors = colors;
        this.sizes = sizes;
        this.children = children;
        this.trademarks = trademarks;
        this.cartItems = cartItems;
        this.favorites = favorites;
        this.productService = productService;
        this.media = media;
    }

    @Transactional
    public ProductDetailDto create(long me, ProductRequest req) {
        validate(req);
        media.requireProductImages(req.images(), me, Set.of());
        Product p = new Product();
        p.setSellerId(me);
        apply(p, req);
        p = products.saveAndFlush(p);
        saveLists(p.getId(), req);
        return productService.buildDetail(p, null, false);
    }

    @Transactional
    public ProductDetailDto update(long me, long id, ProductRequest req) {
        Product p = lockOwned(me, id);
        validate(req);
        Set<String> existing = new HashSet<>();
        images.findByProductIdInOrderByProductIdAscPositionAscIdAsc(List.of(id))
                .forEach(i -> existing.add(i.getUrl()));
        media.requireProductImages(req.images(), me, existing);
        images.deleteByProductId(id); // clears the persistence context
        colors.deleteByProductId(id);
        sizes.deleteByProductId(id);
        p = products.findById(id).orElseThrow(() -> ApiException.notFound("Product not found.")); // lock still held
        apply(p, req);
        p.setUpdatedAt(Timestamps.now());
        p = products.saveAndFlush(p);
        saveLists(id, req);
        return productService.buildDetail(p, null, favorites.existsByUserIdAndProductId(me, id));
    }

    @Transactional
    public void delete(long me, long id) {
        lockOwned(me, id);
        cartItems.deleteByProductId(id); // clears the persistence context
        favorites.deleteByProductId(id);
        Product p = products.findById(id).orElseThrow(() -> ApiException.notFound("Product not found."));
        p.setDeletedAt(Timestamps.now());
        products.saveAndFlush(p);
    }

    @Transactional(readOnly = true)
    public Page<MyProductDto> mine(long me, Pageable pageable) {
        Page<Product> page = products.findBySellerIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(me, pageable);
        List<ProductSummaryDto> summaries = productService.summariesOf(page.getContent());
        List<MyProductDto> out = new ArrayList<>();
        for (int i = 0; i < summaries.size(); i++) {
            Product p = page.getContent().get(i);
            out.add(new MyProductDto(p.getId(), p.getName(), p.getPrice(), p.getLastPrice(), p.getDiscount(),
                    summaries.get(i).imageUrl(), p.getCondition(), Timestamps.format(p.getCreatedAt()),
                    Timestamps.format(p.getUpdatedAt())));
        }
        return new PageImpl<>(out, pageable, page.getTotalElements());
    }

    private Product lockOwned(long me, long id) {
        Product p = products.lockById(id).filter(x -> x.getDeletedAt() == null)
                .orElseThrow(() -> ApiException.notFound("Product not found."));
        if (!Objects.equals(p.getSellerId(), me)) {
            throw ApiException.forbidden("Only the seller can change this product.");
        }
        return p;
    }

    private void validate(ProductRequest req) {
        if (!CONDITIONS.contains(req.condition())) {
            throw ApiException.unprocessable("condition", "Choose NEW or USED.");
        }
        if (!children.existsById(req.childCategoryId())) {
            throw ApiException.unprocessable("childCategoryId", "Choose a sub-category.");
        }
        if (req.trademarkId() != null && !trademarks.existsById(req.trademarkId())) {
            throw ApiException.unprocessable("trademarkId", "Choose a trademark.");
        }
        if (req.sizes() != null) {
            Set<String> seen = new HashSet<>();
            for (String s : req.sizes()) {
                if (!seen.add(s.trim())) {
                    throw ApiException.unprocessable("sizes", "Each size can only be added once.");
                }
            }
        }
        if (req.colors() != null) {
            Set<String> seen = new HashSet<>();
            for (ColorRequest c : req.colors()) {
                if (c == null) {
                    throw ApiException.unprocessable("colors", "Each color needs a name.");
                }
                if (!seen.add(c.name().trim())) {
                    throw ApiException.unprocessable("colors", "Each color can only be added once.");
                }
            }
        }
    }

    private void apply(Product p, ProductRequest req) {
        BigDecimal price = req.price().setScale(2, RoundingMode.HALF_UP);
        BigDecimal last = req.lastPrice() == null ? price : req.lastPrice().setScale(2, RoundingMode.HALF_UP);
        p.setName(req.name().trim());
        p.setDescriptionHtml(HtmlCleaner.clean(req.descriptionHtml()));
        p.setPrice(price);
        p.setLastPrice(last);
        p.setDiscount(discount(price, last));
        p.setCondition(req.condition());
        p.setChildCategoryId(req.childCategoryId());
        p.setTrademarkId(req.trademarkId());
        p.setKeywords(req.keywords() == null || req.keywords().isBlank() ? null : req.keywords().trim());
    }

    public static BigDecimal discount(BigDecimal price, BigDecimal lastPrice) {
        if (lastPrice.compareTo(price) <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return lastPrice.subtract(price).multiply(BigDecimal.valueOf(100))
                .divide(lastPrice, 2, RoundingMode.HALF_UP);
    }

    private void saveLists(long productId, ProductRequest req) {
        List<ProductImage> imageRows = new ArrayList<>();
        for (int i = 0; i < req.images().size(); i++) {
            imageRows.add(new ProductImage(productId, req.images().get(i), i));
        }
        images.saveAll(imageRows);
        if (req.colors() != null) {
            List<ProductColor> rows = new ArrayList<>();
            for (int i = 0; i < req.colors().size(); i++) {
                ColorRequest c = req.colors().get(i);
                rows.add(new ProductColor(productId, c.name().trim(), c.hex(), i));
            }
            colors.saveAll(rows);
        }
        if (req.sizes() != null) {
            List<ProductSize> rows = new ArrayList<>();
            for (int i = 0; i < req.sizes().size(); i++) {
                rows.add(new ProductSize(productId, req.sizes().get(i).trim(), i));
            }
            sizes.saveAll(rows);
        }
    }
}
