package com.doubleclick.marktinhome.ui.user.screens.selling.mine

sealed interface MyProductsEvent {
    data object LoadMore : MyProductsEvent
    data object Retry : MyProductsEvent
    data object Refresh : MyProductsEvent

    /** Delete in a row's menu: opens "Delete this product?". */
    data class AskDelete(val productId: Long) : MyProductsEvent
    data object ConfirmDelete : MyProductsEvent
    data object DismissDelete : MyProductsEvent
    data object ClearMessage : MyProductsEvent

    /** Edit in a row's menu: the editor needs the whole product, so it is loaded first. */
    data class Edit(val productId: Long) : MyProductsEvent

    /** The screen opened the editor with [MyProductsState.editorProduct]. */
    data object EditorOpened : MyProductsEvent
}
