package com.doubleclick.domain

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable

sealed class RequestState<out T>() {
    data object Idle : RequestState<Nothing>()
    data object Loading : RequestState<Nothing>()
    data class Success<T>(val data: T) : RequestState<T>()
    /**
     * [message] is what the apps always had (a key or server text). [fieldErrors] are Laravel's
     * per-field validation messages (`"email" -> ["The email has already been taken."]`, nested
     * paths such as `"sizes.0.price"` kept as sent), and [serverMessage] is the backend's own
     * `message` text; both are optional extras, empty / null when the response had none.
     */
    data class Error(
        val message: String,
        val code: StatusCode = StatusCode.Unknown,
        val fieldErrors: Map<String, List<String>> = emptyMap(),
        val serverMessage: String? = null
    ) : RequestState<Nothing>()

    fun isLoading() = this is Loading
    fun isSuccess() = this is Success
    fun isError() = this is Error

    /**
     * Returns data from a [Success].
     * @throws ClassCastException If the current state is not [Success]
     *  */
    fun getSuccessData() = (this as Success).data
    fun getSuccessDataOrNull(): T? {
        return try {
            (this as Success).data
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Returns an error message from an [Error]
     * @throws ClassCastException If the current state is not [Error]
     *  */
    fun getErrorMessage() = (this as Error).message
    fun getErrorMessageOrEmpty(): String {
        return try {
            (this as Error).message
        } catch (e: Exception) {
            ""
        }
    }

    @Composable
    fun DisplayResult(
        onIdle: (@Composable () -> Unit)? = null,
        onLoading: @Composable () -> Unit,
        onSuccess: @Composable (T) -> Unit,
        onError: @Composable (String) -> Unit,
        transitionSpec: AnimatedContentTransitionScope<*>.() -> ContentTransform = {
            fadeIn(tween(durationMillis = 300)) togetherWith
                    fadeOut(tween(durationMillis = 300))
        }
    ) {
        AnimatedContent(
            targetState = this,
            transitionSpec = transitionSpec,
            label = "Animated State"
        ) { state ->
            when (state) {
                is Idle -> {
                    onIdle?.invoke()
                }

                is Loading -> {
                    onLoading()
                }

                is Success -> {
                    onSuccess(state.getSuccessData())
                }

                is Error -> {
                    onError(state.getErrorMessage())
                }
            }
        }
    }

    fun handelState(
        onIdle: () -> Unit = {},
        onLoading: () -> Unit,
        onSuccess: (T) -> Unit,
        onError: (String) -> Unit,
    ) {
        when (this) {
            is Idle -> {
                onIdle?.invoke()
            }

            is Loading -> {
                onLoading()
            }

            is Success -> {
                onSuccess(getSuccessData())
            }

            is Error -> {
                onError(getErrorMessage())
            }
        }
    }
}