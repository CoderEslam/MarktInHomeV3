package com.doubleclick.marktinhome.catalog;

import com.doubleclick.marktinhome.catalog.dto.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class HomeService {

    private static final int LIMIT = 10;

    private final CatalogService catalog;
    private final ProductService productService;
    private final ProductRepository products;
    private final ParentCategoryRepository parents;
    private final RecentSearchService recentSearches;

    public HomeService(CatalogService catalog, ProductService productService, ProductRepository products,
                       ParentCategoryRepository parents, RecentSearchService recentSearches) {
        this.catalog = catalog;
        this.productService = productService;
        this.products = products;
        this.parents = parents;
        this.recentSearches = recentSearches;
    }

    /**
     * Queries: 2 (categories) + 1 ads + 1 trademarks + 1 top deals + 1 recent searches + 1 per parent category
     * + 1 for the first images of every product on the page. Nothing runs per product.
     */
    public HomeDto home(Long userId) {
        List<ParentCategoryDto> categories = catalog.categories();
        List<Product> deals = products.findTopDeals(PageRequest.of(0, LIMIT));

        List<ParentCategory> sectionParents = new ArrayList<>();
        List<List<Product>> sectionProducts = new ArrayList<>();
        for (ParentCategory p : parents.findAllByOrderBySortOrderAscNameAsc()) {
            List<Product> newest = products.findNewestInParent(p.getId(), PageRequest.of(0, LIMIT));
            if (!newest.isEmpty()) {
                sectionParents.add(p);
                sectionProducts.add(newest);
            }
        }

        List<Product> all = new ArrayList<>(deals);
        sectionProducts.forEach(all::addAll);
        // One IN query for every product's first image, shared by top deals and all sections.
        var summaries = productService.summariesOf(all.stream().distinct().toList());
        var byId = new java.util.HashMap<Long, ProductSummaryDto>();
        summaries.forEach(s -> byId.put(s.id(), s));

        List<HomeSectionDto> sections = new ArrayList<>();
        for (int i = 0; i < sectionParents.size(); i++) {
            ParentCategory p = sectionParents.get(i);
            sections.add(new HomeSectionDto(new NamedRef(p.getId(), p.getName()),
                    sectionProducts.get(i).stream().map(x -> byId.get(x.getId())).toList()));
        }
        return new HomeDto(categories, catalog.ads(),
                deals.stream().map(x -> byId.get(x.getId())).toList(),
                catalog.trademarks(), recentSearches.list(userId), sections);
    }
}
