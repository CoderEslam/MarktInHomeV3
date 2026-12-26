package com.doubleclick.marktinhome.core.qr

/** What a scanned QR code points at. */
sealed interface QrTarget {
    data class User(val id: Long) : QrTarget

    /** A group's numeric id, kept as text. Old group keys are [Legacy]. */
    data class Group(val id: String) : QrTarget

    /** Always a positive number (the parser checks it), kept as text like the share link. */
    data class Product(val id: String) : QrTarget

    /** A post, by its numeric id. */
    data class Post(val id: Long) : QrTarget

    /**
     * An old Firebase [key] of a [kind] (`user|product|group|post`) that only the backend can turn
     * into a numeric id. The key matches [QrRouter]'s key pattern, so it is safe in a request path.
     */
    data class Legacy(val kind: String, val key: String) : QrTarget

    /** Not one of ours (another app's code, a link to another site, `.../NoUrl`...). */
    data object Unknown : QrTarget
}

/** Reads and writes the `marktinhome://{kind}/{id}` codes, the same scheme as the share links. */
object QrRouter {

    private const val SCHEME = "marktinhome://"

    private val KEY = Regex("[A-Za-z0-9_:-]{1,128}")
    private val NUMBER = Regex("-?[0-9]+")
    private val KINDS = setOf("user", "product", "group", "post")
    private val WEB_HOSTS = setOf("www.market.doubleclick.com", "market.doubleclick.com")

    /** What the old app wrote where there was no link. */
    private const val NO_URL = "NoUrl"

    /**
     * The trimmed [text] as one of the shapes: our scheme, the old app's web links, or its
     * `{uid}/chat` and `{groupKey}/group` codes. Scheme and host ignore case, the path does not.
     * A number must be positive and goes straight to its target; any other key must match [KEY]
     * (nothing that could change a request path) and becomes [QrTarget.Legacy]. Anything else is
     * [QrTarget.Unknown].
     */
    fun parse(text: String): QrTarget {
        val trimmed = text.trim()
        val parts = when {
            trimmed.startsWith(SCHEME, ignoreCase = true) -> trimmed.substring(SCHEME.length).split('/')
            else -> webPath(trimmed)?.let { return it }
                ?: return oldCode(trimmed)
        }
        return target(parts, webLink = false)
    }

    /** Null when [text] is not a web link of ours; a target (maybe Unknown) otherwise. */
    private fun webPath(text: String): QrTarget? {
        val scheme = listOf("https://", "http://").firstOrNull { text.startsWith(it, ignoreCase = true) } ?: return null
        // Only a web link may carry a query or a fragment, and they are ignored.
        val rest = text.substring(scheme.length).substringBefore('#').substringBefore('?')
        val parts = rest.split('/')
        if (parts.first().lowercase() !in WEB_HOSTS) return QrTarget.Unknown
        return target(parts.drop(1), webLink = true)
    }

    private fun target(parts: List<String>, webLink: Boolean): QrTarget {
        if (parts.any { it.isEmpty() } || parts.any { it == NO_URL }) return QrTarget.Unknown
        return when (parts.size) {
            2 -> {
                val (first, second) = parts
                when {
                    first in KINDS -> byKind(first, second)
                    // The old post link: `/{groupKey}/{postKey}`.
                    webLink && KEY.matches(first) -> byKind("post", second)
                    else -> QrTarget.Unknown
                }
            }
            4 -> if (parts[0] == "group" && parts[2] == "post" && KEY.matches(parts[1])) byKind("post", parts[3]) else QrTarget.Unknown
            else -> QrTarget.Unknown
        }
    }

    private fun byKind(kind: String, key: String): QrTarget {
        if (NUMBER.matches(key)) {
            val id = key.positiveId() ?: return QrTarget.Unknown
            return when (kind) {
                "user" -> QrTarget.User(id)
                "product" -> QrTarget.Product(key)
                "group" -> QrTarget.Group(key)
                else -> QrTarget.Post(id)
            }
        }
        return if (KEY.matches(key)) QrTarget.Legacy(kind, key) else QrTarget.Unknown
    }

    /** The old app's codes: `{uid}/chat` and `{groupKey}/group`. */
    private fun oldCode(text: String): QrTarget {
        val parts = text.split('/')
        if (parts.size != 2 || parts[0] == NO_URL || !KEY.matches(parts[0])) return QrTarget.Unknown
        return when (parts[1]) {
            "chat" -> QrTarget.Legacy("user", parts[0])
            "group" -> QrTarget.Legacy("group", parts[0])
            else -> QrTarget.Unknown
        }
    }

    /** The code my QR shows. */
    fun userCode(id: Long): String = "${SCHEME}user/$id"

    private fun String.positiveId(): Long? = toLongOrNull()?.takeIf { it > 0 }
}
