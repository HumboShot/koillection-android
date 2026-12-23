package com.humboshot.koillection.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.humboshot.koillection.data.item.Item
import com.humboshot.koillection.data.repository.ItemRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ItemSearchViewModel : ViewModel() {
    private val _state = MutableStateFlow(ItemSearchViewState())
    val state: StateFlow<ItemSearchViewState> = _state.asStateFlow()

    private var job: Job? = null

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        job?.cancel()
        job = viewModelScope.launch {
            // Wait until the user stops typing.
            delay(SEARCH_DELAY_MILLIS)
            runSearch(query)
        }
    }

    fun search() {
        job?.cancel()
        job = viewModelScope.launch { runSearch(_state.value.query) }
    }

    private suspend fun runSearch(query: String) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            _state.update { it.copy(results = emptyList(), searched = false, isLoading = false, error = null) }
            return
        }
        _state.update { it.copy(isLoading = true, error = null) }
        ItemRepository.searchItems(needle)
            .onSuccess { items ->
                _state.update {
                    it.copy(isLoading = false, searched = true, results = items.sortedBy { item -> item.name.lowercase() })
                }
            }
            .onFailure { throwable ->
                _state.update { it.copy(isLoading = false, searched = true, error = throwable.message ?: "Failed to search") }
            }
    }

    private companion object {
        const val SEARCH_DELAY_MILLIS = 400L
    }
}

data class ItemSearchViewState(
    val query: String = "",
    val results: List<Item> = emptyList(),
    val isLoading: Boolean = false,
    val searched: Boolean = false,
    val error: String? = null,
)
