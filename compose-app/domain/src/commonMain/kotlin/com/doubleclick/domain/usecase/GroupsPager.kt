package com.doubleclick.domain.usecase

import com.doubleclick.domain.model.group.GroupSummary

/** The groups list (`GET groups`) for one search text; "" lists every group. */
class GroupsPager(groupUseCase: GroupUseCase) : Pager<String, GroupSummary>(
    idOf = { it.id },
    fetch = { query, page, response -> groupUseCase.getGroups(query, page, response) }
)
