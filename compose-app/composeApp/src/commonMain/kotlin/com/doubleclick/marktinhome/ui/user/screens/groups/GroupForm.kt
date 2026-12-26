package com.doubleclick.marktinhome.ui.user.screens.groups

/** The longest name and details the backend accepts. */
const val GROUP_NAME_MAX = 100
const val GROUP_DETAILS_MAX = 2000

/** The form fields a 422 on `POST groups` / `PUT groups/{id}` can name. */
val GROUP_FORM_FIELDS = setOf("name", "details")

/**
 * The app's own check of a group's name and details (both required), as string-resource keys per
 * field; empty when both are fine.
 */
fun groupFormErrors(name: String, details: String): Map<String, String> = buildMap {
    when {
        name.isBlank() -> put("name", "group_name_empty")
        name.trim().length > GROUP_NAME_MAX -> put("name", "group_name_too_long")
    }
    when {
        details.isBlank() -> put("details", "group_details_empty")
        details.trim().length > GROUP_DETAILS_MAX -> put("details", "group_details_too_long")
    }
}
