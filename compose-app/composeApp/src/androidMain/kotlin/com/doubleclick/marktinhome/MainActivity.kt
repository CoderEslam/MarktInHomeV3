package com.doubleclick.marktinhome

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.doubleclick.marktinhome.core.link.LinkNavigation
import com.doubleclick.marktinhome.core.push.NotificationPermissionRequester
import com.doubleclick.marktinhome.core.push.PushNavigation
import com.doubleclick.marktinhome.push.AndroidNotifications

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* the OS remembers the answer */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        NotificationPermissionRequester.request = ::askNotificationPermissionOnce
        // A recreated activity (savedInstanceState != null) already handled its launch intent.
        if (savedInstanceState == null) {
            handleNotificationTap(intent)
            handleLink(intent)
        }
        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Tapping a notification while the app is already running.
        setIntent(intent)
        handleNotificationTap(intent)
        handleLink(intent)
    }

    override fun onDestroy() {
        if (NotificationPermissionRequester.request == ::askNotificationPermissionOnce) NotificationPermissionRequester.request = null
        super.onDestroy()
    }

    /**
     * A tap carries the push's data keys as extras: Android's own notification for a background
     * push puts them there, and so does ours (AndroidNotifications). A launcher start has none, and
     * PushNavigation ignores extras that are not one of our pushes.
     */
    private fun handleNotificationTap(intent: Intent?) {
        if (intent == null) return
        // A VIEW intent is a link (handleLink), maybe from a web page that can put any extras in it; our taps
        // carry no action (AndroidNotifications.tapIntent) or MAIN (Android's own background push).
        if (intent.action == Intent.ACTION_VIEW) return
        // Reopened from Recents: Android hands back the intent the task started with, a tap already handled.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        try {
            val extras = intent.extras ?: return
            if (!extras.containsKey("category")) return
            PushNavigation.onTapped(AndroidNotifications.PUSH_KEYS.associateWith { key -> extras.getString(key) })
            // Handled once: a re-delivery of this intent must not open the chat again.
            intent.replaceExtras(Bundle())
        } catch (_: RuntimeException) {
            // Extras another app put in the intent that cannot be read (API 23-32 unparcels them here):
            // not one of our taps, and never a reason to crash.
        }
    }

    /** A share link tapped in another app (`intent.data`): LinkNavigation ignores what is not ours. */
    private fun handleLink(intent: Intent?) {
        if (intent == null) return
        // Reopened from Recents: the intent the task started with, a link already handled.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        if (intent.action != Intent.ACTION_VIEW) return
        val url = intent.dataString ?: return
        LinkNavigation.onOpened(url)
        // Handled once: a re-delivery of this intent must not open it again.
        intent.data = null
    }

    /** Android 13+: asks once, after sign-in (MainScreen calls it); never again after the user answered. */
    private fun askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < 33) return
        if (AndroidNotifications.permissionGranted(this)) return
        if (AndroidNotifications.permissionAsked(this)) return
        AndroidNotifications.markPermissionAsked(this)
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
