package com.doubleclick.marktinhome.push

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.notification.OrderPush
import com.doubleclick.domain.notification.PushPayload
import com.doubleclick.domain.notification.PushPolicy
import com.doubleclick.marktinhome.core.chat.OpenChat
import com.doubleclick.marktinhome.core.di.initializeKoin
import com.doubleclick.marktinhome.core.push.PushSync
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderUpdates
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.koin.mp.KoinPlatform

/**
 * The app's Firebase messaging service.
 *
 * Firebase calls [onMessageReceived] when the app is in the foreground (the backend sends
 * notification pushes; in the background Android shows those itself and this is not called), so
 * this is the single place that presents a push while the app is open. Without google-services.json
 * Firebase never starts and this service is never called.
 */
class MarktMessagingService : FirebaseMessagingService() {

    private val main = Handler(Looper.getMainLooper())

    override fun onMessageReceived(message: RemoteMessage) {
        val data: Map<String, String> = message.data
        val title = message.notification?.title
        val body = message.notification?.body
        // Type information only: never a token or the message text.
        Log.d(TAG, "push received: category=${data["category"]} action=${data["action"]}")
        main.post {
            // A process started by a push has no UI yet, so Koin may not be up (idempotent).
            startKoinSafely()
            val event = PushPayload.parse(data) ?: return@post
            // A seller's list or a buyer's orders on screen reload (the push is only a hint).
            if (event is OrderPush) OrderUpdates.pushed()
            if (PushPolicy.shouldShow(event, OpenChat.peerId.value, signedIn())) {
                AndroidNotifications.show(applicationContext, event, title, body, data)
            }
        }
    }

    override fun onNewToken(token: String) {
        main.post {
            startKoinSafely()
            PushSync.onNewToken(token)
        }
    }

    /** Like ResturantKMP's `runCatching { initializeKoin() }`: a push is never a reason to crash. */
    private fun startKoinSafely() {
        try {
            initializeKoin()
        } catch (_: RuntimeException) {
            // Started by another entry point at the same moment, or not startable here.
        }
    }

    private fun signedIn(): Boolean =
        runCatching { KoinPlatform.getKoin().get<SettingsManager>().getToken().isNotEmpty() }.getOrDefault(false)

    companion object {
        private const val TAG = "MarktPush"
        private var disabledLogged = false

        /**
         * App start: fetches this device's token (sent to the backend when signed in). Without
         * google-services.json Firebase has no app: push stays off, logged once, and nothing else
         * here touches Firebase.
         */
        fun start(context: Context) {
            if (FirebaseApp.getApps(context).isEmpty()) {
                if (!disabledLogged) {
                    disabledLogged = true
                    Log.i(TAG, "Push disabled: google-services.json missing")
                }
                return
            }
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token -> PushSync.onNewToken(token) }
                .addOnFailureListener { e -> Log.w(TAG, "Push token unavailable: ${e.javaClass.simpleName}") }
        }
    }
}
