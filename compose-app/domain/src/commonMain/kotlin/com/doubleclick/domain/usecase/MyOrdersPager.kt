package com.doubleclick.domain.usecase

import com.doubleclick.domain.model.order.Order

/** The buyer's orders (`GET orders/mine`); there is no filter, so the query is [Unit]. */
class MyOrdersPager(orderUseCase: OrderUseCase) : Pager<Unit, Order>(
    idOf = { it.id },
    fetch = { _, page, response -> orderUseCase.getMyOrders(page, response) }
)
