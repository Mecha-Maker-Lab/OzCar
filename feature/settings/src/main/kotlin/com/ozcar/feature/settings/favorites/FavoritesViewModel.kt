package com.ozcar.feature.settings.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ozcar.core.domain.model.FavoriteApp
import com.ozcar.core.domain.model.RootState
import com.ozcar.core.domain.repository.RootGateway
import com.ozcar.core.domain.repository.SyncRepository
import com.ozcar.core.domain.result.Outcome
import com.ozcar.core.domain.usecase.MoveFavoriteUseCase
import com.ozcar.core.domain.usecase.ObserveFavoritesUseCase
import com.ozcar.core.domain.usecase.RemoveFavoriteUseCase
import com.ozcar.core.domain.usecase.RestoreFavoriteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** عنصر مفضّل جاهز للعرض. [label] فارغ إن لم يعد التطبيق مثبتًا. */
data class FavoriteItem(val id: String, val packageName: String, val label: String?)

/** حالة شاشة المفضلة: كائن واحد ثابت. */
sealed interface FavoritesUiState {
    data object Loading : FavoritesUiState
    data object Error : FavoritesUiState
    data class Ready(val items: List<FavoriteItem>, val rootState: RootState) : FavoritesUiState
}

/** أحداث الواجهة. */
sealed interface FavoritesEvent {
    data class Move(val from: Int, val to: Int) : FavoritesEvent
    data class Remove(val id: String) : FavoritesEvent
    data object Undo : FavoritesEvent
    data object Retry : FavoritesEvent
}

/** تأثيرات لمرة واحدة (رسالة "أُزيل" مع تراجع). */
sealed interface FavoritesEffect {
    data class Removed(val label: String) : FavoritesEffect
}

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    observe: ObserveFavoritesUseCase,
    root: RootGateway,
    private val move: MoveFavoriteUseCase,
    private val remove: RemoveFavoriteUseCase,
    private val restore: RestoreFavoriteUseCase,
    private val sync: SyncRepository,
) : ViewModel() {

    // مُحفّز إعادة المحاولة بعد خطأ تحميل
    private val retry = MutableStateFlow(0)
    private val effects = Channel<FavoritesEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()

    // آخر عنصر محذوف، للاحتفاظ به حتى يضغط المستخدم "تراجع"
    private var lastRemoved: FavoriteApp? = null

    val state: StateFlow<FavoritesUiState> = retry.flatMapLatest {
        combine(observe(), root.state) { entries, rootState ->
            FavoritesUiState.Ready(
                entries.map { FavoriteItem(it.favorite.id, it.favorite.packageName, it.label) },
                rootState,
            ) as FavoritesUiState
        }.onStart { emit(FavoritesUiState.Loading) }
            .catch { emit(FavoritesUiState.Error) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), FavoritesUiState.Loading)

    fun onEvent(event: FavoritesEvent) {
        when (event) {
            is FavoritesEvent.Move -> viewModelScope.launch { changed(move(event.from, event.to)) }

            is FavoritesEvent.Remove -> viewModelScope.launch {
                val label = (state.value as? FavoritesUiState.Ready)?.items?.firstOrNull { it.id == event.id }
                    ?.let { it.label ?: it.packageName }.orEmpty()
                val result = remove(event.id)
                if (result is Outcome.Success && result.value != null) {
                    lastRemoved = result.value
                    sync.scheduleDebounced()
                    effects.send(FavoritesEffect.Removed(label))
                }
            }

            FavoritesEvent.Undo -> viewModelScope.launch {
                lastRemoved?.let { changed(restore(it)) }
                lastRemoved = null
            }

            FavoritesEvent.Retry -> retry.value++
        }
    }

    // كل تعديل ناجح يجدول مزامنة مؤجلة
    private fun changed(result: Outcome<Unit>) {
        if (result is Outcome.Success) sync.scheduleDebounced()
    }

    private companion object {
        const val STOP_TIMEOUT = 5_000L
    }
}
