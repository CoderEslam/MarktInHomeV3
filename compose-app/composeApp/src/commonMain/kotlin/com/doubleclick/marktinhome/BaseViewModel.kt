package com.doubleclick.marktinhome

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * Base for every screen ViewModel: one immutable [State] exposed as [state], changed only
 * through [onEvent].
 *
 * These are Voyager [ScreenModel]s. `navigator.koinNavigatorScreenModel<T>()` is for navigator-scoped
 * models (one instance for as long as its navigator: auth flow, Home, Main). `koinScreenModel<T>()`
 * is for the shopping screens that can be pushed more than once and need their own model each
 * time (product, product list, order details, ...). Register them in Koin with `factory`, never
 * `single`: Voyager cancels [screenModelScope] when the navigator is disposed, which would leave
 * a shared instance's [state] frozen.
 *
 * The initial state is a constructor argument (rather than an abstract property) so [_state]
 * can be created eagerly without reading a subclass property before it is initialised.
 */
abstract class BaseViewModel<State, Event>(initialState: State) : ScreenModel {

    protected val _state = MutableStateFlow(initialState)

    open val state: StateFlow<State> = _state.asStateFlow()

    protected val currentState: State get() = _state.value

    /** Atomically replaces the state. */
    protected fun updateState(reducer: (State) -> State) = _state.update(reducer)

    /**
     * For ViewModels that load data when the screen first collects [state]:
     * `override val state = stateOnStart { load() }`.
     */
    protected fun stateOnStart(
        started: SharingStarted = SharingStarted.WhileSubscribed(5000L),
        onStart: suspend () -> Unit
    ): StateFlow<State> =
        _state.onStart { onStart() }.stateIn(screenModelScope, started, _state.value)

    abstract fun onEvent(event: Event)
}
