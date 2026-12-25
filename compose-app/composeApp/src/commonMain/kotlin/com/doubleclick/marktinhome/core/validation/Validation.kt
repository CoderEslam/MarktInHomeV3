package com.doubleclick.marktinhome.core.validation

/**
 * Client-side input checks, run before any request is sent so the user gets an immediate message
 * instead of a round trip. Each rule pairs a condition that must hold with the string-resource key
 * to show when it doesn't (resolved by `getErrorMessage`):
 *
 * ```
 * val error = firstInvalid(
 *     email.isValidEmail() to "invalid_email",
 *     password.isNotBlank() to "password_empty",
 * )
 * ```
 */
fun firstInvalid(vararg rules: Pair<Boolean, String>): String? =
    rules.firstOrNull { (isValid, _) -> !isValid }?.second

/** Matches the backend's rule for new passwords (register / reset). */
const val MIN_PASSWORD_LENGTH = 8

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.%-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

fun String.isValidEmail(): Boolean = EMAIL_REGEX.matches(trim())

fun String.isValidNewPassword(): Boolean = length >= MIN_PASSWORD_LENGTH
