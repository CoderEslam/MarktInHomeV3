package com.doubleclick.domain.usecase

import com.doubleclick.domain.model.order.IncomingQuery
import com.doubleclick.domain.model.order.Order

/** The seller's orders (`GET orders/incoming`) for one status filter. */
class IncomingOrdersPager(orderUseCase: OrderUseCase) : Pager<IncomingQuery, Order>(
    idOf = { it.id },
    fetch = { query, page, response -> orderUseCase.getIncoming(query.status, page, response) }
)
