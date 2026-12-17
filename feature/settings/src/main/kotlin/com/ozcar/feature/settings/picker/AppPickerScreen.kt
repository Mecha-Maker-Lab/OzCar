package com.ozcar.feature.settings.picker

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ozcar.designsystem.R as DsR
import com.ozcar.designsystem.component.LoadingState
import com.ozcar.designsystem.component.OzMood
import com.ozcar.designsystem.component.OzStateView
import com.ozcar.designsystem.component.PlainItem
import com.ozcar.designsystem.theme.Oz
import com.ozcar.designsystem.theme.Spacing
import com.ozcar.feature.settings.R
import com.ozcar.feature.settings.common.AppIcon

@Composable
fun AppPickerRoute(viewModel: AppPickerViewModel, iconLoader: suspend (String) -> Bitmap?, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AppPickerScreen(state, iconLoader, viewModel::onEvent, onBack)
}

/** شاشة اختيار التطبيقات: بحث عربي/إنجليزي، والنقر على تطبيق يضيفه إلى المفضلة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerScreen(state: PickerUiState, iconLoader: suspend (String) -> Bitmap?, onEvent: (PickerEvent) -> Unit, onBack: () -> Unit) {
    val c = Oz.colors
    val focus = remember { FocusRequester() }
    // Ctrl+F يركّز على البحث، Esc للرجوع
    val keys = Modifier.onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when {
            e.isCtrlPressed && e.key == Key.F -> {
                focus.requestFocus()
                true
            }

            e.key == Key.Escape -> {
                onBack()
                true
            }

            else -> false
        }
    }
    Scaffold(
        modifier = keys,
        containerColor = c.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.picker_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(DsR.drawable.ic_arrow_back), stringResource(R.string.settings_back)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background, titleContentColor = c.ink, navigationIconContentColor = c.ink),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = Spacing.md)) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { onEvent(PickerEvent.Query(it)) },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    placeholder = { Text(stringResource(R.string.picker_search)) },
                    leadingIcon = { Icon(painterResource(DsR.drawable.ic_search), null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onEvent(PickerEvent.Query("")) }) {
                                Icon(painterResource(DsR.drawable.ic_close), stringResource(R.string.picker_clear))
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.focus, unfocusedBorderColor = c.border),
                )
                Spacer(Modifier.size(Spacing.sm))
                when {
                    state.loading -> LoadingState(stringResource(R.string.picker_loading))

                    state.error || state.items.isEmpty() -> OzStateView(
                        OzMood.SEARCHING,
                        stringResource(R.string.picker_empty_title),
                        stringResource(R.string.picker_empty_message),
                        actionLabel = if (state.query.isNotEmpty()) stringResource(R.string.picker_clear) else null,
                        onAction = { onEvent(PickerEvent.Query("")) },
                    )

                    else -> LazyColumn(contentPadding = PaddingValues(bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        items(state.items, key = { it.app.packageName }) { item -> PickerRow(item, iconLoader, onEvent) }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

// صف تطبيق: النقر يضيفه؛ المضاف يظهر بعلامة صح ولا يُضاف مرتين
@Composable
private fun PickerRow(item: PickerItem, iconLoader: suspend (String) -> Bitmap?, onEvent: (PickerEvent) -> Unit) {
    val c = Oz.colors
    val addLabel = stringResource(R.string.picker_add_action, item.app.label)
    val addedLabel = stringResource(R.string.picker_added)
    PlainItem(
        Modifier.fillMaxWidth().semantics {
            contentDescription = addLabel
            if (item.added) stateDescription = addedLabel
        },
        onClick = if (item.added) null else ({ onEvent(PickerEvent.Add(item.app.packageName)) }),
    ) {
        AppIcon(item.app.packageName, iconLoader)
        Spacer(Modifier.width(Spacing.md))
        Text(item.app.label, style = MaterialTheme.typography.bodyLarge, color = c.ink, modifier = Modifier.weight(1f))
        Icon(
            painterResource(if (item.added) DsR.drawable.ic_check_circle else DsR.drawable.ic_add),
            null,
            tint = if (item.added) c.success else c.ink,
            modifier = Modifier.size(24.dp),
        )
    }
}
