package com.doubleclick.marktinhome.core.di

import com.doubleclick.data.SettingsManager
import com.doubleclick.data.createHttpClient
import com.doubleclick.data.createHttpClientSendFile
import com.doubleclick.marktinhome.getSettings
import io.ktor.client.HttpClient
import org.koin.core.context.startKoin
import org.koin.core.logger.Level
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Qualifier of the multipart upload client: `get<HttpClient>(SEND_FILE_CLIENT)`. */
val SEND_FILE_CLIENT = named("sendFile")

val appModule = module {

    single<SettingsManager> {
        SettingsManager(getSettings())
    }
    single<HttpClient> {
        createHttpClient(get())
    }
    single<HttpClient>(SEND_FILE_CLIENT) {
        createHttpClientSendFile(get())
    }
    // Per feature, in this order (see ResturantKMP):
    // single { XApiService(get()) }
    // single<XRepo> { XRepoImpl(get()) }
    // single { XUseCase(get()) }
    // factory { XViewModel(get()) }
}

fun initializeKoin() {
    // Idempotent: more than one entry point may start Koin.
    if (org.koin.mp.KoinPlatform.getKoinOrNull() != null) return
    startKoin {
        printLogger(Level.DEBUG)
        modules(appModule)
    }
}
