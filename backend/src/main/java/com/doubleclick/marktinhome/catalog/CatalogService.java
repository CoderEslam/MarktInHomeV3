package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final ParentCategoryRepository parents;
    private final ChildCategoryRepository children;
    private final TrademarkRepository trademarks;
    private final AdvertisementRepository ads;

    public CatalogService(ParentCategoryRepository parents, ChildCategoryRepository children,
                          TrademarkRepository trademarks, AdvertisementRepository ads) {
        this.parents = parents;
        this.children = children;
        this.trademarks = trademarks;
        this.ads = ads;
    }

    /** Two queries total, children grouped in memory. */
    public List<ParentCategoryDto> categories() {
        Map<Long, List<ChildCategoryDto>> byParent = new LinkedHashMap<>();
        for (ChildCategory c : children.findAllByOrderByNameAsc()) {
            byParent.computeIfAbsent(c.getParentId(), k -> new ArrayList<>())
                    .add(new ChildCategoryDto(c.getId(), c.getParentId(), c.getName(), c.getImageUrl()));
        }
        return parents.findAllByOrderBySortOrderAscNameAsc().stream()
                .map(p -> new ParentCategoryDto(p.getId(), p.getName(), p.getImageUrl(), p.getSortOrder(),
                        byParent.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    public List<TrademarkDto> trademarks() {
        return trademarks.findAllByOrderByNameAsc().stream()
                .map(t -> new TrademarkDto(t.getId(), t.getName(), t.getImageUrl())).toList();
    }

    public List<AdDto> ads() {
        return ads.findAllByOrderByCreatedAtDescIdDesc().stream()
                .map(a -> new AdDto(a.getId(), a.getText(), a.getImageUrl())).toList();
    }
}
