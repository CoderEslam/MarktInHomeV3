package com.doubleclick.marktinhome

import cafe.adriel.voyager.core.screen.Screen
import com.doubleclick.data.json
import com.doubleclick.domain.model.order.Order
import com.doubleclick.marktinhome.ui.auth.forgot.ForgotPasswordScreen
import com.doubleclick.marktinhome.ui.auth.forgot.ResetPasswordScreen
import com.doubleclick.marktinhome.ui.auth.login.LoginScreen
import com.doubleclick.marktinhome.ui.auth.register.RegisterScreen
import com.doubleclick.marktinhome.ui.onboarding.OnboardingScreen
import com.doubleclick.marktinhome.ui.start.StartScreen
import com.doubleclick.marktinhome.ui.user.MainScreen
import com.doubleclick.marktinhome.ui.user.screens.cart.CartScreen
import com.doubleclick.marktinhome.ui.user.screens.cart.CheckoutScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.conversations.ConversationsScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.users.ChatUsersScreen
import com.doubleclick.marktinhome.ui.user.screens.favorites.FavoritesScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupsScreen
import com.doubleclick.marktinhome.ui.user.screens.home.HomeScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.details.OrderDetailsScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.product.ProductScreen
import com.doubleclick.marktinhome.ui.user.screens.product.comments.CommentsScreen
import com.doubleclick.marktinhome.ui.user.screens.products.ProductsScreen
import com.doubleclick.marktinhome.ui.user.screens.profile.ProfileScreen
import com.doubleclick.marktinhome.ui.user.screens.profile.editProfile.EditProfileScreen
import com.doubleclick.marktinhome.ui.user.screens.search.SearchScreen
import java.io.ByteArrayOutputStream
import java.io.ObjectOutputStream
import kotlin.test.Test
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
        ConversationsScreen(), ChatUsersScreen(), ChatScreen(userId = 7)
    )

    @Test
    fun everyPushedScreenSerializes() {
        screens.forEach { screen ->
            val bytes = ByteArrayOutputStream()
            ObjectOutputStream(bytes).use { it.writeObject(screen) }
            assertTrue(bytes.size() > 0, "${screen::class.simpleName} wrote nothing")
        }
    }
}
