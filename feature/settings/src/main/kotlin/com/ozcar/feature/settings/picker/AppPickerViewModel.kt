package com.ozcar.feature.settings.picker

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ozcar.core.domain.model.InstalledApp
import com.ozcar.core.domain.repository.FavoritesRepository
import com.ozcar.core.domain.repository.SyncRepository
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.usecase.AddFavoriteUseCase
import com.ozcar.core.domain.usecase.SearchInstalledAppsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** تطبيق في قائمة الاختيار، مع علامة إن كان مضافًا مسبقًا. */
data class PickerItem(val app: InstalledApp, val added: Boolean)

/** حالة شاشة الاختيار. نص البحث محفوظ في SavedStateHandle ليبقى بعد موت العملية. */
data class PickerUiState(
    val query: String = "",
    val loading: Boolean = true,
    val items: List<PickerItem> = emptyList(),
    val error: Boolean = false,
)

sealed interface PickerEvent {
    data class Query(val text: String) : PickerEvent
    data class Add(val packageName: String) : PickerEvent
}

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class AppPickerViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val search: SearchInstalledAppsUseCase,
    private val add: AddFavoriteUseCase,
    favorites: FavoritesRepository,
    private val sync: SyncRepository,
) : ViewModel() {

    private val query = saved.getStateFlow(KEY_QUERY, "")

    // البحث يُطبَّق بعد توقف قصير عن الكتابة، ويتجاهل التشكيل والهمزات
    private val results = query.debounce(DEBOUNCE_MS).mapLatest { search(it) }

    val state: StateFlow<PickerUiState> = combine(query, results, favorites.favorites) { q, apps, favs ->
        val added = favs.map { it.packageName }.toSet()
        PickerUiState(q, loading = false, items = apps.map { PickerItem(it, it.packageName in added) })
    }.onStart { emit(PickerUiState(query.value)) }
        .catch { emit(PickerUiState(query.value, loading = false, error = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), PickerUiState(query.value))

    fun onEvent(event: PickerEvent) {
        when (event) {
            is PickerEvent.Query -> saved[KEY_QUERY] = event.text
            is PickerEvent.Add -> viewModelScope.launch {
                if (add(event.packageName) is Outcome.Success) sync.scheduleDebounced()
            }
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val DEBOUNCE_MS = 150L
        const val STOP_TIMEOUT = 5_000L
    }
}
