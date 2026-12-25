package com.doubleclick.marktinhome.push

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.doubleclick.domain.notification.ChatPush
import com.doubleclick.domain.notification.OrderPush
import com.doubleclick.domain.notification.PushEvent
import com.doubleclick.marktinhome.MainActivity
import com.doubleclick.marktinhome.R

/**
 * Native notifications for pushes that arrive while the app is open, one per conversation (tag
 * `chat_<conversation>`: a new message replaces the older one) and one per order (`order_<id>`).
 * A tap opens MainActivity with the push's data as extras (see MainActivity.handleNotificationTap).
 *
 * Who presents what (nothing is shown twice):
 * - App in the background / closed: Android itself shows the push from its notification block, in
 *   the backend's channel (`chat` / `orders`, created here at app start) with the manifest's
 *   default icon and color. This class is not involved.
 * - App in the foreground: Firebase hands the push to MarktMessagingService, which asks
 *   PushPolicy and calls [show].
 */
object AndroidNotifications {

    /** Channel ids: the backend's `android.notification.channel_id` (ChatPushListener, OrderPushListener). */
    const val CHANNEL_CHAT = "chat"
    const val CHANNEL_ORDERS = "orders"

    /** The data keys of both pushes; a tap's intent carries them as String extras. */
    val PUSH_KEYS = listOf(
        "category", "action", "conversation_id", "sender_id", "sender_name", "message_id", "order_id", "status"
    )

    private const val NOTIFICATION_ID = 1
    private const val PREFS = "notification-prefs"
    private const val KEY_PERMISSION_ASKED = "post_notifications_asked"

    /** Both channels, at app start, so background pushes land in them. Android keeps the user's settings per id. */
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(
                    CHANNEL_CHAT,
                    context.getString(R.string.notification_channel_chat),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_chat_desc)
                    // The lock screen shows that a message came, not its text.
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_ORDERS,
                    context.getString(R.string.notification_channel_orders),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_orders_desc)
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                },
            )
        )
    }

    /**
     * Shows [event] with the backend's [title] / [body] (written for the recipient), falling back to
     * a generic title. [data] goes into the tap's extras. False when notifications are off.
     */
    fun show(context: Context, event: PushEvent, title: String?, body: String?, data: Map<String, String>): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        ensureChannels(context)
        val channel = when (event) {
            is ChatPush -> CHANNEL_CHAT
            is OrderPush -> CHANNEL_ORDERS
        }
        val tag = tagFor(event)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title?.takeIf { it.isNotBlank() } ?: context.getString(fallbackTitle(event)))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setCategory(if (event is ChatPush) NotificationCompat.CATEGORY_MESSAGE else NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            // The lock screen shows only the app name: no message text for whoever holds the phone.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, channel)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(context.getString(R.string.app_name))
                    .build()
            )
            .setContentIntent(tapIntent(context, tag, data))
            .build()
        return try {
            manager.notify(tag, NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS was revoked between the check and the call.
            false
        }
    }

    /** Sign-out: no notification of the previous account stays on screen. */
    fun clearAll(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
    }

    fun tagFor(event: PushEvent): String = when (event) {
        // One per conversation; a push without the conversation id still groups by the sender.
        is ChatPush -> event.conversationId?.let { "chat_$it" } ?: "chat_user_${event.senderId}"
        is OrderPush -> "order_${event.orderId}"
    }

    private fun fallbackTitle(event: PushEvent): Int = when (event) {
        is ChatPush -> R.string.notification_chat_title
        is OrderPush ->
            if (event.action == OrderPush.NEW_ORDER) R.string.notification_new_order_title
            else R.string.notification_order_update_title
    }

    private fun tapIntent(context: Context, tag: String, data: Map<String, String>): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data.filterKeys { it in PUSH_KEYS }.forEach { (key, value) -> putExtra(key, value) }
        }
        // One PendingIntent per tag, so taps on two chats' notifications open their own chat.
        return PendingIntent.getActivity(
            context,
            tag.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Android 13+ asks once; true when it was asked already (the answer, yes or no, is final). */
    fun permissionAsked(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_PERMISSION_ASKED, false)

    fun markPermissionAsked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_PERMISSION_ASKED, true).apply()
    }

    fun permissionGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
}
