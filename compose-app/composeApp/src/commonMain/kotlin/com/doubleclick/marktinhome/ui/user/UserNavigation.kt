package com.doubleclick.marktinhome.ui.user

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import com.doubleclick.data.json
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSort
import com.doubleclick.domain.model.order.Order
import com.doubleclick.marktinhome.core.qr.QrTarget
import com.doubleclick.marktinhome.ui.user.screens.qr.MyQrScreen
import com.doubleclick.marktinhome.ui.user.screens.qr.scan.ScanQrScreen
import com.doubleclick.marktinhome.ui.user.screens.admin.ads.AdminAdsScreen
import com.doubleclick.marktinhome.ui.user.screens.admin.categories.AdminCategoriesScreen
import com.doubleclick.marktinhome.ui.user.screens.admin.form.AdminItemFormScreen
import com.doubleclick.marktinhome.ui.user.screens.admin.trademarks.AdminTrademarksScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.conversations.ConversationsScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer.StoryViewerScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.users.ChatUsersScreen
import com.doubleclick.marktinhome.ui.user.screens.favorites.FavoritesScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.create.CreateGroupScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.group.GroupScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.group.edit.EditGroupScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.post.PostEditorScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.post.detail.PostScreen
import com.doubleclick.marktinhome.ui.user.screens.link.OpenLinkScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.details.OrderDetailsScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.product.ProductScreen
import com.doubleclick.marktinhome.ui.user.screens.product.comments.CommentsScreen
import com.doubleclick.marktinhome.ui.user.screens.products.ProductsScreen
import com.doubleclick.marktinhome.ui.user.screens.profile.editProfile.EditProfileScreen
import com.doubleclick.marktinhome.ui.user.screens.search.SearchScreen
import com.doubleclick.marktinhome.ui.user.screens.dashboard.DashboardScreen
import com.doubleclick.marktinhome.ui.user.screens.selling.editor.ProductEditorScreen
import com.doubleclick.marktinhome.ui.user.screens.selling.mine.MyProductsScreen

// Called on a screen's own navigator (`LocalNavigator.currentOrThrow`): the screen opens inside the
// tab and the bottom bar stays. A route that must cover the whole app would search the parents
// for the navigator showing MainScreen, as WorkspacesScreen does in ResturantKMP (never the
// top-most parent: that is BottomSheetNavigator's, where a push lands in a hidden sheet).

fun Navigator.openProduct(productId: Long) = push(ProductScreen(productId))

fun Navigator.openProducts(query: ProductQuery) = push(
    ProductsScreen(
        query = query.query,
        parentCategoryId = query.parentCategoryId,
        childCategoryId = query.childCategoryId,
        trademarkId = query.trademarkId,
        sort = query.sort.name
    )
)

fun Navigator.openCategory(parentCategoryId: Long) =
    openProducts(ProductQuery(parentCategoryId = parentCategoryId))

fun Navigator.openTrademark(trademarkId: Long) =
    openProducts(ProductQuery(trademarkId = trademarkId))

fun Navigator.openTopDeals() = openProducts(ProductQuery(sort = ProductSort.TOP_DEALS))

fun Navigator.openSearch() = push(SearchScreen())

fun Navigator.openComments(productId: Long) = push(CommentsScreen(productId))

fun Navigator.openFavorites() = push(FavoritesScreen())

fun Navigator.openMyOrders() = push(MyOrdersScreen())

fun Navigator.openIncomingOrders() = push(IncomingOrdersScreen())

fun Navigator.openOrder(order: Order, asSeller: Boolean) = push(OrderDetailsScreen(json().encodeToString(order), asSeller))

fun Navigator.openEditProfile() = push(EditProfileScreen())

fun Navigator.openConversations() = push(ConversationsScreen())

/** The chat with [userId], the other person. */
fun Navigator.openChat(userId: Long) = push(ChatScreen(userId))

fun Navigator.openChatUsers() = push(ChatUsersScreen())

/** The stories full screen, from [userId]'s first one. */
fun Navigator.openStoryViewer(userId: Long) = push(StoryViewerScreen(userId))

/** A group's page; [groupId] is the numeric id or an old Firebase key. */
fun Navigator.openGroup(groupId: String) = push(GroupScreen(groupId))

fun Navigator.openCreateGroup() = push(CreateGroupScreen())

/** Editing group [groupId] (its owner only). */
fun Navigator.openEditGroup(groupId: Long) = push(EditGroupScreen(groupId))

/** Writing a post in group [groupId], or editing the post in [postJson] (null for a new one). */
fun Navigator.openPostEditor(groupId: Long, postJson: String?) = push(PostEditorScreen(groupId, postJson))

/** One post with its comments. */
fun Navigator.openPost(postId: Long) = push(PostScreen(postId))

/** My sales: totals, charts and a map of where the buyers are. */
fun Navigator.openDashboard() = push(DashboardScreen())

/** The products I sell. */
fun Navigator.openMyProducts() = push(MyProductsScreen())

/** Creating a product, or editing the one in [productJson] (my own; null for a new one). */
fun Navigator.openProductEditor(productJson: String?) = push(ProductEditorScreen(productJson))

/** Admin: the categories with their sub-categories. */
fun Navigator.openAdminCategories() = push(AdminCategoriesScreen())

fun Navigator.openAdminTrademarks() = push(AdminTrademarksScreen())

fun Navigator.openAdminAds() = push(AdminAdsScreen())

/** My name, avatar and the QR code others scan to chat with me. */
fun Navigator.openMyQr() = push(MyQrScreen())

fun Navigator.openScanQr() = push(ScanQrScreen())

/**
 * What a scanned code points at, in place of the scanner (Back then returns to where the scan started,
 * not to a camera that would read the same code again). A product code's id is always a positive number.
 */
fun Navigator.replaceWithQrTarget(target: QrTarget) {
    target.toScreen()?.let { replace(it) }
}

/** The screen a link or code points at; null for [QrTarget.Unknown] and a product id that is not a number. */
fun QrTarget.toScreen(): Screen? = when (this) {
    is QrTarget.User -> ChatScreen(id)
    is QrTarget.Group -> GroupScreen(id)
    is QrTarget.Product -> id.toLongOrNull()?.let { ProductScreen(it) }
    is QrTarget.Post -> PostScreen(id)
    is QrTarget.Legacy -> OpenLinkScreen(kind, key)
    QrTarget.Unknown -> null
}

/**
 * The admin form for [kind] (an AdminKind name: CATEGORY, CHILD, TRADEMARK or AD), editing the item in
 * [itemJson] (null for a new one); [parentId] is the parent a new sub-category starts with.
 */
fun Navigator.openAdminItemForm(kind: String, itemJson: String?, parentId: Long?) =
    push(AdminItemFormScreen(kind, itemJson, parentId))
