package com.doubleclick.marktinhome

import cafe.adriel.voyager.core.screen.Screen
import com.doubleclick.data.json
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.order.Order
import com.doubleclick.marktinhome.ui.auth.forgot.ForgotPasswordScreen
import com.doubleclick.marktinhome.ui.auth.forgot.ResetPasswordScreen
import com.doubleclick.marktinhome.ui.auth.login.LoginScreen
import com.doubleclick.marktinhome.ui.auth.register.RegisterScreen
import com.doubleclick.marktinhome.ui.onboarding.OnboardingScreen
import com.doubleclick.marktinhome.ui.start.StartScreen
import com.doubleclick.marktinhome.ui.user.MainScreen
import com.doubleclick.domain.model.catalog.Ad
import com.doubleclick.marktinhome.ui.user.screens.admin.ads.AdminAdsScreen
import com.doubleclick.marktinhome.ui.user.screens.admin.categories.AdminCategoriesScreen
import com.doubleclick.marktinhome.ui.user.screens.admin.form.AdminItemFormScreen
import com.doubleclick.marktinhome.ui.user.screens.admin.trademarks.AdminTrademarksScreen
import com.doubleclick.marktinhome.ui.user.screens.cart.CartScreen
import com.doubleclick.marktinhome.ui.user.screens.cart.CheckoutScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.conversations.ConversationsScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.users.ChatUsersScreen
import com.doubleclick.marktinhome.ui.user.screens.favorites.FavoritesScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.create.CreateGroupScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.group.GroupScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.group.edit.EditGroupScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.list.GroupsScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.post.PostEditorScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.post.detail.PostScreen
import com.doubleclick.marktinhome.ui.user.screens.link.OpenLinkScreen
import com.doubleclick.marktinhome.ui.user.screens.home.HomeScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.details.OrderDetailsScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.product.ProductScreen
import com.doubleclick.marktinhome.ui.user.screens.product.comments.CommentsScreen
import com.doubleclick.marktinhome.ui.user.screens.products.ProductsScreen
import com.doubleclick.marktinhome.ui.user.screens.qr.MyQrScreen
import com.doubleclick.marktinhome.ui.user.screens.qr.scan.ScanQrScreen
import com.doubleclick.marktinhome.ui.user.screens.profile.ProfileScreen
import com.doubleclick.marktinhome.ui.user.screens.profile.editProfile.EditProfileScreen
import com.doubleclick.marktinhome.ui.user.screens.search.SearchScreen
import com.doubleclick.marktinhome.ui.user.screens.selling.editor.ProductEditorScreen
import com.doubleclick.marktinhome.ui.user.screens.dashboard.DashboardScreen
import com.doubleclick.marktinhome.ui.user.screens.selling.mine.MyProductsScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.media.ImageViewerScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.media.VideoPlayerScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer.StoryViewerScreen
import com.doubleclick.marktinhome.ui.user.tabs.CartTab
import com.doubleclick.marktinhome.ui.user.tabs.GroupsTab
import com.doubleclick.marktinhome.ui.user.tabs.HomeTab
import com.doubleclick.marktinhome.ui.user.tabs.ProfileTab
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Voyager saves the navigator's screens in the saved-state Bundle, and on Android a Screen is
 * java.io.Serializable: one screen holding a type that is not serializable crashes the app when
 * it goes to the background. Every screen that is pushed is written here exactly as that would.
 */
class ScreenSerializationTest {

    private val screens: List<Screen> = listOf(
        StartScreen(), OnboardingScreen(), LoginScreen(), RegisterScreen(),
        ForgotPasswordScreen(), ResetPasswordScreen(), MainScreen(),
        HomeScreen(), CartScreen(), CheckoutScreen(total = 12.5), FavoritesScreen(), GroupsScreen(),
        MyOrdersScreen(), IncomingOrdersScreen(),
        OrderDetailsScreen(json().encodeToString(Order(id = 5)), asSeller = true),
        ProductScreen(productId = 3), CommentsScreen(productId = 3),
        ProductsScreen(query = "shoe", parentCategoryId = 1, childCategoryId = 2, trademarkId = 3, sort = "TOP_DEALS"),
        ProfileScreen(), EditProfileScreen(), SearchScreen(),
        ConversationsScreen(), ChatUsersScreen(), ChatScreen(userId = 7), StoryViewerScreen(startUserId = 7),
        ImageViewerScreen(url = "/files/a.jpg"), VideoPlayerScreen(url = "/files/a.mp4"),
        GroupScreen(groupId = "1"), CreateGroupScreen(), EditGroupScreen(groupId = 1),
        PostEditorScreen(groupId = 1, postJson = null), PostEditorScreen(groupId = 1, postJson = json().encodeToString(Post(id = 4))),
        PostScreen(postId = 4),
        MyProductsScreen(), DashboardScreen(), ProductEditorScreen(productJson = null),
        ProductEditorScreen(productJson = json().encodeToString(ProductDetail(id = 9))),
        AdminCategoriesScreen(), AdminTrademarksScreen(), AdminAdsScreen(),
        MyQrScreen(), ScanQrScreen(), OpenLinkScreen(kind = "group", linkKey = "-Nabc_12"),
        AdminItemFormScreen(kind = "CATEGORY", itemJson = null, parentId = null),
        AdminItemFormScreen(kind = "CHILD", itemJson = null, parentId = 3),
        AdminItemFormScreen(kind = "AD", itemJson = json().encodeToString(Ad(id = 5, text = "Sale", imageUrl = "/files/a.png")), parentId = null)
    )

    private fun <T : Any> roundTrip(value: T): T {
        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(value) }
        @Suppress("UNCHECKED_CAST")
        return ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use { it.readObject() } as T
    }

    @Test
    fun everyPushedScreenSerializes() {
        screens.forEach { screen ->
            val bytes = ByteArrayOutputStream()
            ObjectOutputStream(bytes).use { it.writeObject(screen) }
            assertTrue(bytes.size() > 0, "${screen::class.simpleName} wrote nothing")
        }
    }

    /**
     * The tab navigator keeps its tabs in the saved state too: a tab restored after the activity was
     * recreated must be the tab itself, or the bottom bar shows none selected.
     */
    @Test
    fun everyTabRestoresAsTheSameTab() {
        listOf(HomeTab, CartTab, GroupsTab, ProfileTab).forEach { tab ->
            assertSame(tab, roundTrip(tab), "${tab::class.simpleName} came back as another instance")
        }
    }

    /**
     * Voyager keys a screen's models by the screen's key: two copies of one screen (in two tabs, or
     * one over the other) must not share them, and a restored screen must find its own again.
     */
    @Test
    fun screensThatCanBeOpenTwiceHaveTheirOwnKeys() {
        val twice: List<() -> Screen> = listOf(
            { ConversationsScreen() }, { ChatScreen(userId = 7) }, { ChatUsersScreen() },
            { StoryViewerScreen(startUserId = 7) }, { ProductScreen(productId = 3) }, { ProductsScreen(query = "shoe") },
            { CommentsScreen(productId = 3) }, { OrderDetailsScreen(json().encodeToString(Order(id = 5)), asSeller = true) },
            { ImageViewerScreen(url = "/files/a.jpg") }, { VideoPlayerScreen(url = "/files/a.mp4") },
            { MyOrdersScreen() }, { IncomingOrdersScreen() }, { GroupsScreen() }, { GroupScreen(groupId = "1") },
            { CreateGroupScreen() }, { EditGroupScreen(groupId = 1) },
            { PostEditorScreen(groupId = 1, postJson = null) }, { PostScreen(postId = 4) },
            { MyProductsScreen() }, { DashboardScreen() }, { ProductEditorScreen(productJson = null) },
            { AdminCategoriesScreen() }, { AdminTrademarksScreen() }, { AdminAdsScreen() },
            { MyQrScreen() }, { ScanQrScreen() }, { OpenLinkScreen(kind = "group", linkKey = "-Nabc_12") },
            { AdminItemFormScreen(kind = "TRADEMARK", itemJson = null, parentId = null) }
        )
        twice.forEach { create ->
            val first = create()
            val second = create()
            assertNotEquals(first.key, second.key, "two ${first::class.simpleName} share one key")
            assertEquals(first.key, roundTrip(first).key, "${first::class.simpleName}'s key changed when restored")
        }
    }
}
