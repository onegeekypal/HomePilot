Purpose

This project shares Kotlin Multiplatform ViewModels with SwiftUI.

All shared async APIs must be compatible with Swift by using:
• KMP-ObservableViewModel
• KMP-NativeCoroutines

Agents must follow the rules below when writing Kotlin shared code.

⸻

Core Principles

1. Shared ViewModels must work on Android and SwiftUI.
2. UI state must be observable from SwiftUI.
3. Coroutines must be exported to Swift async APIs.
4. Shared code must remain platform-agnostic.

⸻

ViewModel Rules

Always extend the correct ViewModel

import com.rickclephas.kmp.observableviewmodel.ViewModel

class ExampleViewModel : ViewModel()

Never use:

androidx.lifecycle.ViewModel

⸻

Use the library StateFlow implementation

import com.rickclephas.kmp.observableviewmodel.MutableStateFlow

Correct:

private val _state = MutableStateFlow(viewModelScope, UiState())
val state = _state.asStateFlow()

The scope parameter is required for SwiftUI observation. ￼

⸻

Use the library stateIn

import com.rickclephas.kmp.observableviewmodel.stateIn

Never import:

kotlinx.coroutines.flow.stateIn

⸻

Use viewModelScope

viewModelScope.launch { }

Do not create custom coroutine scopes.

⸻

Swift Interop Rules

All coroutine APIs exposed to Swift must use NativeCoroutines annotations.

⸻

StateFlow

@NativeCoroutinesState
val state: StateFlow<UiState>

Swift will receive:

stateValue
stateFlow

⸻

Suspend functions

@NativeCoroutines
suspend fun loadData(): Data

Generates Swift async API.

⸻

Flow

@NativeCoroutines
val updates: Flow<Data>

⸻

UI State Pattern

ViewModels must expose a single immutable state model.

data class UiState(
val loading: Boolean = false,
val data: List<Item> = emptyList(),
val error: String? = null
)

⸻

State storage:

private val _state = MutableStateFlow(viewModelScope, UiState())

@NativeCoroutinesState
val state = _state.asStateFlow()

⸻

State updates:

_state.update { it.copy(loading = true) }

⸻

Example ViewModel

class ArticlesViewModel(
private val repo: ArticlesRepository
) : ViewModel() {

    private val _state = MutableStateFlow(viewModelScope, ArticlesState())

    @NativeCoroutinesState
    val state = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val articles = repo.getArticles()
            _state.update { it.copy(articles = articles) }
        }
    }

}

⸻

Child ViewModels

If a ViewModel exposes another ViewModel:

@NativeCoroutinesRefinedState
val child: StateFlow<ChildViewModel?>

This prevents Swift from prematurely deallocating child view models.

⸻

Architecture

Shared code must follow this structure:

SwiftUI / Android UI
↓
Shared ViewModel
↓
UseCases
↓
Repositories
↓
Data Sources

Only ViewModels expose state to UI.

⸻

Naming Conventions

Use predictable names for Swift interop.

Kotlin Swift
state stateValue, stateFlow
items itemsValue, itemsFlow
loadData()    async loadData()

⸻

Forbidden Patterns

Agents must never generate:

androidx.lifecycle.ViewModel
GlobalScope.launch
runBlocking
LiveData
MutableStateFlow exposed publicly
callback-based APIs
platform-specific UI code
CoroutineScope in ViewModel constructor


