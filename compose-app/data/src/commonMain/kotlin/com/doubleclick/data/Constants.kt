package com.doubleclick.data

object Constants {

    const val DEBUGMODE = true

    // ---------------------------------------------------------------------------------------
    // Backend server: the ONLY place to choose it. Each host must end with "/".
    // 10.0.2.2 is the Android emulator's address for the PC running the backend (port 8080).
    // On a physical phone use the PC's LAN IP instead, e.g. "http://192.168.1.5:8080/".
    // ---------------------------------------------------------------------------------------
    const val LOCAL_HOST = "http://10.0.2.2:8080/"

    const val HOST = LOCAL_HOST

    /** The backend serves its API under /api/v1/ and uploaded files under /files/. */
    const val BASE_URL = "${HOST}api/v1/"

    const val TOKEN_KEY = "TOKEN_KEY"
    const val USER_KEY = "USER_KEY"
    const val ONBOARDING_DONE_KEY = "ONBOARDING_DONE_KEY"

    // Endpoints, relative to BASE_URL.
    const val LOGIN = "auth/login"
    const val REGISTER = "auth/register"
    const val LOGOUT = "auth/logout"
    const val FORGOT_PASSWORD = "auth/forgot-password"
    const val RESET_PASSWORD = "auth/reset-password"

    const val ME = "me"
    const val UPLOADS = "uploads"

    const val HOME = "home"
    const val CATEGORIES = "categories"
    const val PRODUCTS = "products"
    const val FAVORITES = "favorites"
    const val CART = "cart"
    const val ORDERS = "orders"
    const val CHECKOUT = "orders/checkout"
    const val MY_ORDERS = "orders/mine"
    const val INCOMING_ORDERS = "orders/incoming"

    const val DEVICES = "me/devices"
    const val CONVERSATIONS = "conversations"
    const val UNREAD_COUNT = "conversations/unread-count"
    const val USERS = "users"
    const val LINKS = "links"
    const val MESSAGES = "messages"
    const val STORIES = "stories"
    const val GROUPS = "groups"
    const val POSTS = "posts"
    const val COMMENTS = "comments"

    const val MY_PRODUCTS = "products/mine"
    const val TRADEMARKS = "trademarks"
    const val ADS = "ads"
    const val ADMIN_CATEGORIES = "admin/categories"
    const val ADMIN_CHILD_CATEGORIES = "admin/child-categories"
    const val ADMIN_TRADEMARKS = "admin/trademarks"
    const val ADMIN_ADS = "admin/ads"
    const val DASHBOARD = "dashboard"

    /** The live chat socket: [HOST] with http -> ws (https -> wss), plus "ws". */
    val SOCKET_URL = HOST.replaceFirst("http", "ws") + "ws"
}
