import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.jetBrains.kotlin.plugin.serialization)
}

// Push needs this app's google-services.json (Firebase project marketinhome-99d25, package
// com.doubleclick.marktinhome.compose; git-ignored). Without it the app builds and runs with push
// off (MarktMessagingService.start logs "Push disabled").
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.googleServices.get().pluginId)
}

kotlin {
    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
            freeCompilerArgs += listOf("-Xbinary=bundleId=com.doubleclick.marktinhome.compose")
        }
    }

    compilerOptions {
        optIn.add("dev.glint.compose.core.ExperimentalGlintApi")
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.maps.compose)
            implementation(libs.play.services.maps)
            implementation(libs.play.services.location)
            // Chat media: playback, and a video's first frame as its thumbnail.
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.ui)
            implementation(libs.coil.video)
            // Push notifications (FCM); active only with google-services.json.
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.messaging)
            // QR scanning: the camera preview and frames, read by ML Kit's bundled barcode model.
            implementation(libs.camerax.camera2)
            implementation(libs.camerax.lifecycle)
            implementation(libs.camerax.view)
            implementation(libs.mlkit.barcode.scanning)
        }

        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.multiplatform.settings.test)
            implementation(libs.ktor.client.mock)
        }

        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            // Voyager's BottomSheetNavigator uses Material 2 at runtime (as in ResturantKMP).
            implementation(libs.compose.material)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.components.uiToolingPreview)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.serialization)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinxSerializationJson)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.voyager.navigator)
            implementation(libs.voyager.screenModel)
            implementation(libs.voyager.bottomSheetNavigator)
            implementation(libs.voyager.tabNavigator)
            implementation(libs.voyager.transitions)
            implementation(libs.voyager.koin)
            implementation(libs.multiplatform.settings)
            implementation(libs.multiplatform.settings.coroutines)
            implementation(libs.multiplatform.settings.serialization)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
            implementation(libs.glint)
            implementation(libs.composeIcons.featherIcons)
            // Its material3 1.11 alpha would replace the app's material3 1.9.0: only the foundation
            // editor (BasicRichTextEditor) and RichTextState are used, so the app keeps its own.
            implementation(libs.richeditor.compose.get().toString()) {
                exclude(group = "org.jetbrains.compose.material3")
            }
            // My QR code (drawn in Compose; built on Compose 1.10, so the app's 1.11.1 wins).
            implementation(libs.qrose)
            implementation(project(":data"))
            implementation(project(":domain"))
        }
    }
}

// iosX64 is dropped: Compose Multiplatform 1.11 publishes no x64 simulator artifacts.
compose.resources {
    packageOfResClass = "com.doubleclick.marktinhome.generated.resources"
}

android {
    namespace = "com.doubleclick.marktinhome"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.doubleclick.marktinhome.compose"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    debugImplementation(libs.compose.ui.tooling)
}
