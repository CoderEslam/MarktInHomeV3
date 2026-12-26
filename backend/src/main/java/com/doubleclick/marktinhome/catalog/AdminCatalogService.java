package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.*;
import com.doubleclick.marktinhome.common.ApiException;
import com.doubleclick.marktinhome.common.GlobalExceptionHandler;
import com.doubleclick.marktinhome.common.MediaRules;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class AdminCatalogService {

    static final String HAS_PRODUCTS = "Move or delete this category's products first.";
    static final String DUPLICATE_TRADEMARK = "A trademark with this name already exists.";

    private final ParentCategoryRepository parents;
    private final ChildCategoryRepository children;
    private final TrademarkRepository trademarks;
    private final AdvertisementRepository ads;
    private final ProductRepository products;
    private final MediaRules media;

    public AdminCatalogService(ParentCategoryRepository parents, ChildCategoryRepository children,
                               TrademarkRepository trademarks, AdvertisementRepository ads,
                               ProductRepository products, MediaRules media) {
        this.parents = parents;
        this.children = children;
        this.trademarks = trademarks;
        this.ads = ads;
        this.products = products;
        this.media = media;
    }

    // ---- parent categories ----

    public ParentCategoryDto createCategory(long adminId, CategoryRequest req) {
        media.requireOwnImage(req.imageUrl(), adminId, "imageUrl", null);
        ParentCategory p = new ParentCategory();
        apply(p, req);
        return toDto(parents.save(p));
    }

    public ParentCategoryDto updateCategory(long adminId, long id, CategoryRequest req) {
        ParentCategory p = parents.findById(id).orElseThrow(() -> ApiException.notFound("Category not found."));
        media.requireOwnImage(req.imageUrl(), adminId, "imageUrl", p.getImageUrl());
        apply(p, req);
        return toDto(parents.save(p));
    }

    public void deleteCategory(long id) {
        ParentCategory p = parents.lockById(id).orElseThrow(() -> ApiException.notFound("Category not found."));
        // InnoDB: PESSIMISTIC_WRITE is FOR UPDATE, and a product insert takes a shared lock on its sub-category row
        // in the FK check. So locking the sub-categories waits for an uncommitted insert to end, and the count
        // below (its snapshot starts after the locks are granted) then sees that product. An insert arriving after
        // our locks waits for us and then fails its FK check. The FK RESTRICT at DELETE time stays the backstop,
        // mapped to the same 409 below.
        List<Long> childIds = children.lockByParentId(id).stream().map(ChildCategory::getId).toList();
        if (!childIds.isEmpty() && products.countByChildCategoryIds(childIds) > 0) {
            throw ApiException.conflict(HAS_PRODUCTS);
        }
        try {
            parents.delete(p);
            parents.flush();
        } catch (DataIntegrityViolationException e) {
            throw hasProducts(e);
        }
    }

    /** A product slipped in after the count: the FK (1451) refused the delete. Anything else is not ours. */
    private static RuntimeException hasProducts(DataIntegrityViolationException e) {
        return GlobalExceptionHandler.isConflict(e) ? ApiException.conflict(HAS_PRODUCTS) : e;
    }

    private void apply(ParentCategory p, CategoryRequest req) {
        p.setName(req.name().trim());
        p.setImageUrl(req.imageUrl());
        p.setSortOrder(req.sortOrder());
    }

    private ParentCategoryDto toDto(ParentCategory p) {
        List<ChildCategoryDto> kids = children.findAllByOrderByNameAsc().stream()
                .filter(c -> c.getParentId().equals(p.getId())).map(this::toDto).toList();
        return new ParentCategoryDto(p.getId(), p.getName(), p.getImageUrl(), p.getSortOrder(), kids);
    }

    // ---- sub-categories ----

    public ChildCategoryDto createChild(long adminId, ChildCategoryRequest req) {
        requireParent(req.parentId());
        media.requireOwnImage(req.imageUrl(), adminId, "imageUrl", null);
        ChildCategory c = new ChildCategory();
        c.setParentId(req.parentId());
        c.setName(req.name().trim());
        c.setImageUrl(req.imageUrl());
        return toDto(children.save(c));
    }

    public ChildCategoryDto updateChild(long adminId, long id, ChildCategoryRequest req) {
        ChildCategory c = children.findById(id).orElseThrow(() -> ApiException.notFound("Sub-category not found."));
        requireParent(req.parentId());
        media.requireOwnImage(req.imageUrl(), adminId, "imageUrl", c.getImageUrl());
        c.setParentId(req.parentId());
        c.setName(req.name().trim());
        c.setImageUrl(req.imageUrl());
        return toDto(children.save(c));
    }

    public void deleteChild(long id) {
        ChildCategory c = children.lockById(id).orElseThrow(() -> ApiException.notFound("Sub-category not found."));
        // Same InnoDB locking as deleteCategory: the FOR UPDATE waits for a racing product insert to end.
        if (products.countByChildCategoryIds(List.of(id)) > 0) {
            throw ApiException.conflict(HAS_PRODUCTS);
        }
        try {
            children.delete(c);
            children.flush();
        } catch (DataIntegrityViolationException e) {
            throw hasProducts(e);
        }
    }

    private void requireParent(Long parentId) {
        if (!parents.existsById(parentId)) {
            throw ApiException.unprocessable("parentId", "Choose a category.");
        }
    }

    private ChildCategoryDto toDto(ChildCategory c) {
        return new ChildCategoryDto(c.getId(), c.getParentId(), c.getName(), c.getImageUrl());
    }

    // ---- trademarks ----

    public TrademarkDto createTrademark(long adminId, TrademarkRequest req) {
        String name = req.name().trim();
        if (trademarks.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict(DUPLICATE_TRADEMARK);
        }
        media.requireOwnImage(req.imageUrl(), adminId, "imageUrl", null);
        Trademark t = new Trademark();
        t.setName(name);
        t.setImageUrl(req.imageUrl());
        return saveTrademark(t);
    }

    public TrademarkDto updateTrademark(long adminId, long id, TrademarkRequest req) {
        Trademark t = trademarks.findById(id).orElseThrow(() -> ApiException.notFound("Trademark not found."));
        String name = req.name().trim();
        if (trademarks.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw ApiException.conflict(DUPLICATE_TRADEMARK);
        }
        media.requireOwnImage(req.imageUrl(), adminId, "imageUrl", t.getImageUrl());
        t.setName(name);
        t.setImageUrl(req.imageUrl());
        return saveTrademark(t);
    }

    /** Flushes so a race on the UNIQUE name surfaces here, as the same 409 as the pre-check. */
    private TrademarkDto saveTrademark(Trademark t) {
        try {
            t = trademarks.saveAndFlush(t);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict(DUPLICATE_TRADEMARK);
        }
        return new TrademarkDto(t.getId(), t.getName(), t.getImageUrl());
    }

    public void deleteTrademark(long id) {
        Trademark t = trademarks.findById(id).orElseThrow(() -> ApiException.notFound("Trademark not found."));
        trademarks.delete(t);
        trademarks.flush();
    }

    // ---- ads ----

    public AdDto createAd(long adminId, AdRequest req) {
        media.requireOwnImage(req.imageUrl(), adminId, "imageUrl", null);
        Advertisement a = new Advertisement();
        a.setText(req.text());
        a.setImageUrl(req.imageUrl());
        a.setCreatedBy(adminId);
        return toDto(ads.save(a));
    }

    public AdDto updateAd(long adminId, long id, AdRequest req) {
        Advertisement a = ads.findById(id).orElseThrow(() -> ApiException.notFound("Ad not found."));
        media.requireOwnImage(req.imageUrl(), adminId, "imageUrl", a.getImageUrl());
        a.setText(req.text());
        a.setImageUrl(req.imageUrl());
        return toDto(ads.save(a));
    }

    public void deleteAd(long id) {
        ads.delete(ads.findById(id).orElseThrow(() -> ApiException.notFound("Ad not found.")));
    }

    private AdDto toDto(Advertisement a) {
        return new AdDto(a.getId(), a.getText(), a.getImageUrl());
    }
}
