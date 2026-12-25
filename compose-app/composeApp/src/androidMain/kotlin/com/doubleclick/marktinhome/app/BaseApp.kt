package com.doubleclick.marktinhome.app

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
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
