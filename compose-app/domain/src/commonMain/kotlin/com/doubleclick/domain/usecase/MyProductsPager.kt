package com.doubleclick.domain.usecase

import com.doubleclick.domain.model.catalog.MyProduct

/** "My products" (`GET products/mine`); there is no filter, so the key is Unit. */
class MyProductsPager(sellerUseCase: SellerUseCase) : Pager<Unit, MyProduct>(
    idOf = { it.id },
    fetch = { _, page, response -> sellerUseCase.getMyProducts(page, MY_PRODUCTS_PER_PAGE, response) }
)

const val MY_PRODUCTS_PER_PAGE = 20
