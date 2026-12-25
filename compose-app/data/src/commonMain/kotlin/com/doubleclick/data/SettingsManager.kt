package com.doubleclick.data

import com.doubleclick.domain.model.user.User
import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.ObservableSettings
import com.russhwolf.settings.Settings
import com.russhwolf.settings.coroutines.getBooleanStateFlow
import com.russhwolf.settings.coroutines.getStringOrNullFlow
import com.russhwolf.settings.coroutines.getStringOrNullStateFlow
import com.russhwolf.settings.get
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.serializer

class SettingsManager(private val settings: Settings) {

    // Default, not IO: the settings flows do no blocking I/O, and IO does not exist in the browser.
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default)

    @OptIn(ExperimentalSettingsApi::class)
    val observableSettings: ObservableSettings = settings.makeObservable()

    fun saveString(key: String, value: String) {
        observableSettings.putString(key, value)
    }

    fun getString(key: String, defaultValue: String = ""): String {
        return observableSettings[key] ?: defaultValue
    }

    @OptIn(ExperimentalSettingsApi::class)
    fun getStringFlow(key: String): StateFlow<String?> {
        return observableSettings.getStringOrNullStateFlow(scope, key)
    }

    fun saveInt(key: String, value: Int) {
        settings.putInt(key, value)
    }

    fun getInt(key: String, defaultValue: Int = 0): Int {
        return settings[key] ?: defaultValue
    }


    fun saveBoolean(key: String, value: Boolean) {
        settings.putBoolean(key, value)
    }

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean {
        return settings[key] ?: defaultValue
    }

    fun remove(key: String) {
        settings.remove(key)
    }

    fun contains(key: String): Boolean {
        return settings.hasKey(key)
    }

    private inline fun <reified T> saveObject(value: T?, key: String) {
        value?.let {
            try {
                observableSettings.putString(key, it.toJson())
            } catch (e: ConcurrentModificationException) {

            }
        }
    }

    private inline fun <reified T> saveObjectFlow(value: T?, key: String) {
        value?.let {
            observableSettings.putString(key, it.toJson())
        }
    }

    @OptIn(ExperimentalSettingsApi::class)
    private inline fun <reified T> getObject(key: String, defaultValue: T? = null): T? {
        observableSettings.getStringOrNullStateFlow(scope, key)
        val result = (observableSettings[key] ?: "").fromJson<T>()
        return result ?: defaultValue
    }

    fun saveUser(user: User) {
        saveObject(user, Constants.USER_KEY)
    }

    fun getUser(): User {
        return getObject(Constants.USER_KEY, defaultValue = User()) ?: User()
    }

    fun getUser(user: (User) -> Unit) {
        user(getUser())
    }

    /** Emits the saved user now and again on every [saveUser], so screens update live. */
    @OptIn(ExperimentalSettingsApi::class)
    fun getUserFlow(): Flow<User> {
        return observableSettings.getStringOrNullFlow(Constants.USER_KEY)
            .map { it.fromJson<User>() ?: User() }
    }

    // Written through observableSettings so the token flow below sees every change.
    fun saveToken(token: String) {
        observableSettings.putString(Constants.TOKEN_KEY, token)
    }

    fun getToken(): String {
        return getString(Constants.TOKEN_KEY, "")
    }

    @OptIn(ExperimentalSettingsApi::class)
    fun getTokenFlow(): StateFlow<String?> {
        return observableSettings.getStringOrNullStateFlow(scope, Constants.TOKEN_KEY)
    }

    fun setOnboardingDone() {
        observableSettings.putBoolean(Constants.ONBOARDING_DONE_KEY, true)
    }

    fun isOnboardingDone(): Boolean {
        return getBoolean(Constants.ONBOARDING_DONE_KEY, false)
    }

    /** Persists a signed-in session: the user object and the bearer token the HTTP client sends. */
    fun saveSession(token: String, user: User) {
        saveUser(user)
        saveToken(token)
    }

    /** Removes the signed-in session (token and user). The onboarding flag is a device fact, so it stays. */
    fun clearSession() {
        observableSettings.remove(Constants.TOKEN_KEY)
        observableSettings.remove(Constants.USER_KEY)
    }

    fun clear() {
        settings.clear()
        observableSettings.clear()
    }

    @OptIn(ExperimentalSettingsApi::class)
    fun getBooleanFlow(key: String, defaultValue: Boolean): StateFlow<Boolean> {
        return observableSettings.getBooleanStateFlow(scope, key, defaultValue)
    }

    fun putBoolean(key: String, value: Boolean) {
        observableSettings.putBoolean(key, value)
    }

    inline fun <reified T> T.toJson(): String {
        return json().encodeToString(serializer<T>(), this)
    }


    inline fun <reified T> String?.fromJson(): T? {
        return try {
            if (this != null) json().decodeFromString(
                serializer<T>(),
                this
            ) else this
        } catch (e: Exception) {
            // Never print the message: a decode error can echo the JSON (PII).
            return null
        }
    }
}