package com.doubleclick.marktinhome.core.qr

/** What a scanned QR code points at. */
sealed interface QrTarget {
    data class User(val id: Long) : QrTarget

    /** The numeric id or an old Firebase key, as `openGroup` takes it. */
    data class Group(val id: String) : QrTarget

    /** Always a positive number (the parser checks it), kept as text like the share link. */
    data class Product(val id: String) : QrTarget

    /** Not one of ours (another app's code, the old app's `<uid>/chat`, a web link...). */
    data object Unknown : QrTarget
}

/** Reads and writes the `marktinhome://{kind}/{id}` codes, the same scheme as the share links. */
object QrRouter {

    private const val SCHEME = "marktinhome://"

    /** A group's numeric id or old Firebase key (`-Nabc_12`): nothing that could change the request path. */
    private val GROUP_ID = Regex("[A-Za-z0-9_-]{1,128}")

    /**
     * The trimmed [text] when it is our scheme with exactly two path parts. A user or product id must
     * be a positive number (products open by their numeric id), a group id a plain key ([GROUP_ID]);
     * anything else is [QrTarget.Unknown].
     */
    fun parse(text: String): QrTarget {
        val trimmed = text.trim()
        if (!trimmed.startsWith(SCHEME, ignoreCase = true)) return QrTarget.Unknown
        val parts = trimmed.substring(SCHEME.length).split('/')
        if (parts.size != 2 || parts.any { it.isBlank() }) return QrTarget.Unknown
        val (kind, id) = parts
        return when (kind.lowercase()) {
            "user" -> id.positiveId()?.let { QrTarget.User(it) }
            // The id goes into the `groups/{id}` path: only a plain key gets that far.
            "group" -> id.takeIf { GROUP_ID.matches(it) }?.let { QrTarget.Group(it) }
            "product" -> id.positiveId()?.let { QrTarget.Product(id) }
            else -> null
        } ?: QrTarget.Unknown
    }

    /** The code my QR shows. */
    fun userCode(id: Long): String = "${SCHEME}user/$id"

    private fun String.positiveId(): Long? = toLongOrNull()?.takeIf { it > 0 }
}
