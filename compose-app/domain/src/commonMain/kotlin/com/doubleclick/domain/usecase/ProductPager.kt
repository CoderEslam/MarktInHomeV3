package com.doubleclick.domain.usecase

import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSummary

/** The paged `GET products` for one [ProductQuery]; every rule lives in [Pager]. */
class ProductPager(catalogUseCase: CatalogUseCase) : Pager<ProductQuery, ProductSummary>(
    idOf = { it.id },
    fetch = { query, page, response -> catalogUseCase.getProducts(query, page, response) }
)
