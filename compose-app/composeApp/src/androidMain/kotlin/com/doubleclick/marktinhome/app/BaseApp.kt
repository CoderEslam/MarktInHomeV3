package com.doubleclick.marktinhome.app

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
import com.doubleclick.marktinhome.core.di.initializeKoin
import com.doubleclick.marktinhome.core.push.PushSync
import com.doubleclick.marktinhome.push.AndroidNotifications
import com.doubleclick.marktinhome.push.MarktMessagingService

class BaseApp : Application(), SingletonImageLoader.Factory {

    init {
        instance = this
    }

    override fun onCreate() {
        super.onCreate()
        // Before any push: background pushes are shown by Android in these channels.
        AndroidNotifications.ensureChannels(this)
        PushSync.clearNotifications = { AndroidNotifications.clearAll(this) }
        // Koin before the token fetch: a token that arrives before the first screen is sent, not dropped
        // (idempotent: App() and the messaging service call it too).
        try {
            initializeKoin()
        } catch (_: RuntimeException) {
            // App() starts it again (and shows nothing worse than before) if it failed here.
        }
        // Off (logged once) without google-services.json.
        MarktMessagingService.start(this)
    }

    /** Coil's app-wide loader: the default one, plus a video's first frame as its image (chat video thumbnails). */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .build()

    companion object {
        private lateinit var instance: BaseApp

        fun applicationContext(): Context = instance.applicationContext
    }
}
