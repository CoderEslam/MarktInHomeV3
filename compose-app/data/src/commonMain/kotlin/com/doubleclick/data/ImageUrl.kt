package com.doubleclick.data

/**
 * Full URL of an image, or null when there is none (null, blank or the literal "null"). Absolute
 * URLs are kept as they are; the backend's `/files/...` paths get the host in front.
 */
fun imageUrl(raw: String?): String? {
    val value = raw?.trim()
    if (value.isNullOrEmpty() || value.equals("null", ignoreCase = true)) return null
    if (value.startsWith("http")) return value
    return Constants.HOST.trimEnd('/') + "/" + value.trimStart('/')
}
