package com.ozcar.feature.settings.favorites

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ozcar.core.domain.model.RootState
import com.ozcar.designsystem.R as DsR
import com.ozcar.designsystem.component.LoadingState
import com.ozcar.designsystem.component.OzMood
import com.ozcar.designsystem.component.OzStateView
import com.ozcar.designsystem.component.PatternBackground
import com.ozcar.designsystem.component.PillButton
import com.ozcar.designsystem.component.RivetedCard
import com.ozcar.designsystem.theme.Oz
import com.ozcar.designsystem.theme.Spacing
import com.ozcar.feature.settings.R
import com.ozcar.feature.settings.common.AppIcon
import com.ozcar.feature.settings.common.ShortcutsDialog
import com.ozcar.feature.settings.common.TimeFormat

/** الشاشة الرئيسية على الهاتف: قائمة مفضلة السيارة وترتيبها. */
@Composable
fun FavoritesRoute(
    viewModel: FavoritesViewModel,
    iconLoader: suspend (String) -> Bitmap?,
    onAdd: () -> Unit,
    onOpenSettings: () -> Unit,
    banner: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val removedFmt = stringResource(R.string.home_removed)
    val undo = stringResource(R.string.home_undo)
    // رسالة الحذف مع زر تراجع
    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            if (effect is FavoritesEffect.Removed) {
                val result = snackbar.showSnackbar(removedFmt.format(effect.label), undo, duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) viewModel.onEvent(FavoritesEvent.Undo)
            }
        }
    }
    FavoritesScreen(state, snackbar, iconLoader, viewModel::onEvent, onAdd, onOpenSettings, banner)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    state: FavoritesUiState,
    snackbar: SnackbarHostState,
    iconLoader: suspend (String) -> Bitmap?,
    onEvent: (FavoritesEvent) -> Unit,
    onAdd: () -> Unit,
    onOpenSettings: () -> Unit,
    banner: @Composable () -> Unit,
) {
    val c = Oz.colors
    var showShortcuts by rememberSaveable { mutableStateOf(false) }
    var confirmRemove by rememberSaveable { mutableStateOf<String?>(null) }
    // اختصارات لوحة المفاتيح: Ctrl+N للإضافة، Ctrl+/ للقائمة
    val keys = Modifier.onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown || !e.isCtrlPressed) return@onPreviewKeyEvent false
        when (e.key) {
            Key.N -> onAdd().let { true }

            Key.Slash -> {
                showShortcuts = true
                true
            }

            else -> false
        }
    }
    Scaffold(
        modifier = keys,
        containerColor = c.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_title), style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(painterResource(DsR.drawable.ic_tune), stringResource(R.string.home_settings))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background, titleContentColor = c.ink, actionIconContentColor = c.ink),
            )
        },
        bottomBar = { banner() },
    ) { padding ->
        PatternBackground(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                FavoritesUiState.Loading -> LoadingState(stringResource(R.string.home_loading))

                FavoritesUiState.Error -> OzStateView(
                    OzMood.CONFUSED,
                    stringResource(R.string.home_error_title),
                    stringResource(R.string.home_error_message),
                    actionLabel = stringResource(R.string.sync_retry),
                    actionIcon = DsR.drawable.ic_refresh,
                    onAction = { onEvent(FavoritesEvent.Retry) },
                )

                is FavoritesUiState.Ready -> if (state.items.isEmpty()) {
                    Column(Modifier.fillMaxSize()) {
                        RootCard(state.rootState, onOpenSettings)
                        OzStateView(
                            OzMood.WAVING,
                            stringResource(R.string.home_empty_title),
                            stringResource(R.string.home_empty_message),
                            actionLabel = stringResource(R.string.home_add_first),
                            actionIcon = DsR.drawable.ic_add,
                            onAction = onAdd,
                        )
                    }
                } else {
                    FavoritesList(state, iconLoader, onEvent, onAdd, onOpenSettings, onAskRemove = { confirmRemove = it })
                }
            }
        }
    }
    // تأكيد الحذف قبل التنفيذ، مع تراجع بعده
    val ready = state as? FavoritesUiState.Ready
    val pending = ready?.items?.firstOrNull { it.id == confirmRemove }
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text(stringResource(R.string.home_remove_title)) },
            text = { Text(stringResource(R.string.home_remove_message, pending.label ?: pending.packageName)) },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(FavoritesEvent.Remove(pending.id))
                    confirmRemove = null
                }) {
                    Text(stringResource(R.string.home_remove), color = c.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text(stringResource(R.string.cancel), color = c.ink) } },
            containerColor = c.surface,
        )
    }
    if (showShortcuts) ShortcutsDialog { showShortcuts = false }
}

// بطاقة تنبيه root تظهر فقط إن لم تُمنح الصلاحية
@Composable
private fun RootCard(rootState: RootState, onOpenSettings: () -> Unit) {
    if (rootState == RootState.GRANTED || rootState == RootState.CHECKING) return
    RivetedCard(Modifier.fillMaxWidth().padding(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(DsR.drawable.ic_shield_lock), null, tint = Oz.colors.warning, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.home_root_card_title), style = MaterialTheme.typography.titleMedium, color = Oz.colors.ink)
        }
        Spacer(Modifier.size(Spacing.xs))
        Text(stringResource(R.string.home_root_card_message), style = MaterialTheme.typography.bodyMedium, color = Oz.colors.inkMuted)
        Spacer(Modifier.size(Spacing.sm))
        PillButton(stringResource(R.string.home_open_setup), onOpenSettings, filled = false)
    }
}

@Composable
private fun FavoritesList(
    state: FavoritesUiState.Ready,
    iconLoader: suspend (String) -> Bitmap?,
    onEvent: (FavoritesEvent) -> Unit,
    onAdd: () -> Unit,
    onOpenSettings: () -> Unit,
    onAskRemove: (String) -> Unit,
) {
    // على الشاشات العريضة نحدّ عرض القائمة حتى لا تتمدد الأسطر
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 720.dp).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item { RootCard(state.rootState, onOpenSettings) }
            item {
                Text(
                    stringResource(R.string.home_subtitle) + " " +
                        pluralStringResource(R.plurals.favorites_count, state.items.size, TimeFormat.number(state.items.size)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Oz.colors.inkMuted,
                )
            }
            itemsIndexed(state.items, key = { _, fav -> fav.id }) { index, item ->
                FavoriteRow(item, index, state.items.size, iconLoader, onEvent, onAskRemove, Modifier.animateItem())
            }
            item {
                Spacer(Modifier.size(Spacing.sm))
                PillButton(stringResource(R.string.home_add), onAdd, icon = DsR.drawable.ic_add)
            }
        }
    }
}

// صف مفضّل: أيقونة، اسم، أزرار نقل، حذف. يدعم قائمة النقر الأيمن والإجراءات المخصصة لقارئ الشاشة
@Composable
private fun FavoriteRow(
    item: FavoriteItem,
    index: Int,
    count: Int,
    iconLoader: suspend (String) -> Bitmap?,
    onEvent: (FavoritesEvent) -> Unit,
    onAskRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Oz.colors
    val name = item.label ?: item.packageName
    val up = stringResource(R.string.home_move_up)
    val down = stringResource(R.string.home_move_down)
    val removeLabel = stringResource(R.string.home_remove)
    var menu by remember { mutableStateOf(false) }
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(modifier) {
        RivetedCard(
            Modifier
                .fillMaxWidth()
                .hoverable(hover)
                .pointerInput(Unit) {
                    // النقر الأيمن بالفأرة يفتح قائمة الإجراءات
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) menu = true
                        }
                    }
                }
                .semantics {
                    customActions = listOfNotNull(
                        if (index > 0) {
                            CustomAccessibilityAction(up) {
                                onEvent(FavoritesEvent.Move(index, index - 1))
                                true
                            }
                        } else {
                            null
                        },
                        if (index < count - 1) {
                            CustomAccessibilityAction(down) {
                                onEvent(FavoritesEvent.Move(index, index + 1))
                                true
                            }
                        } else {
                            null
                        },
                        CustomAccessibilityAction(removeLabel) {
                            onAskRemove(item.id)
                            true
                        },
                    )
                },
            contentPadding = PaddingValues(start = Spacing.md, end = Spacing.xs, top = Spacing.md, bottom = Spacing.sm),
        ) {
            Row(
                Modifier.fillMaxWidth().background(if (hovered) c.hovered else c.surface),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(TimeFormat.number(index + 1), style = MaterialTheme.typography.labelLarge, color = c.inkMuted, modifier = Modifier.width(24.dp))
                AppIcon(item.packageName, iconLoader)
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, color = c.ink, maxLines = 1)
                    if (item.label == null) {
                        Text(stringResource(R.string.home_not_installed), style = MaterialTheme.typography.bodySmall, color = c.warning)
                    }
                }
                IconButton(onClick = { onEvent(FavoritesEvent.Move(index, index - 1)) }, enabled = index > 0) {
                    Icon(painterResource(DsR.drawable.ic_keyboard_arrow_up), up)
                }
                IconButton(onClick = { onEvent(FavoritesEvent.Move(index, index + 1)) }, enabled = index < count - 1) {
                    Icon(painterResource(DsR.drawable.ic_keyboard_arrow_down), down)
                }
                IconButton(onClick = { onAskRemove(item.id) }) {
                    Icon(painterResource(DsR.drawable.ic_delete), stringResource(R.string.home_item_actions, name), tint = c.error)
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (index > 0) {
                DropdownMenuItem(text = { Text(up) }, onClick = {
                    menu = false
                    onEvent(FavoritesEvent.Move(index, index - 1))
                })
            }
            if (index < count - 1) {
                DropdownMenuItem(text = { Text(down) }, onClick = {
                    menu = false
                    onEvent(FavoritesEvent.Move(index, index + 1))
                })
            }
            DropdownMenuItem(text = { Text(removeLabel, color = c.error) }, onClick = {
                menu = false
                onAskRemove(item.id)
            })
        }
    }
}
