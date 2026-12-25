package com.doubleclick.data

/**
 * This device's push token, shared by the app and the data layer.
 *
 * [deviceToken] is the FCM token once the platform knows it (null while Firebase is not
 * configured); sign-out sends it so the backend stops pushing the account to this device.
 */
object PushRegistration {

    var deviceToken: String? = null
}
