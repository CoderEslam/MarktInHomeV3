package com.doubleclick.data

fun String.isNotNullOrEmptyString(): Boolean {
    return !(this.isEmpty() || this.isBlank() || this == "null" || this == "")
}
