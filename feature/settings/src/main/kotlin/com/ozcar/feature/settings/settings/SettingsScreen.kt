package com.ozcar.feature.settings.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ozcar.core.domain.model.AccessMode
import com.ozcar.core.domain.model.AppLanguage
import com.ozcar.core.domain.model.DarkStyle
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.core.domain.model.RootState
import com.ozcar.core.domain.model.SyncErrorKind
import com.ozcar.core.domain.model.ThemeMode
import com.ozcar.designsystem.R as DsR
import com.ozcar.designsystem.component.MechanicalLoader
import com.ozcar.designsystem.component.PillButton
import com.ozcar.designsystem.component.PlainItem
import com.ozcar.designsystem.component.RivetedCard
import com.ozcar.designsystem.theme.Oz
import com.ozcar.designsystem.theme.Spacing
import com.ozcar.feature.settings.R
import com.ozcar.feature.settings.common.ParentalGateDialog
import com.ozcar.feature.settings.common.PillChoice
import com.ozcar.feature.settings.common.SectionHeader
import com.ozcar.feature.settings.common.SettingsHost
import com.ozcar.feature.settings.common.SwitchRow
import com.ozcar.feature.settings.common.TimeFormat
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(viewModel: SettingsViewModel, host: SettingsHost, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsScreen(state, host, viewModel::onEvent, { viewModel.crashLogText() }, onBack)
}

/** إجراء خارجي محمي بالبوابة الأبوية. */
private enum class GatedAction { SHARE, CONTACT, MORE_APPS, PRIVACY }

/**
 * شاشة الإعدادات الكاملة على الهاتف. على الشاشات العريضة (≥ 840dp) تُقسم الأقسام على عمودين.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: SettingsUiState, host: SettingsHost, onEvent: (SettingsEvent) -> Unit, crashLog: suspend () -> String, onBack: () -> Unit) {
    val c = Oz.colors
    Scaffold(
        modifier = Modifier.onPreviewKeyEvent { e ->
            (e.type == KeyEventType.KeyDown && e.key == Key.Escape).also { if (it) onBack() }
        },
        containerColor = c.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(DsR.drawable.ic_arrow_back), stringResource(R.string.settings_back)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background, titleContentColor = c.ink, navigationIconContentColor = c.ink),
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val wide = maxWidth >= 840.dp
            val first: @Composable ColumnScope.() -> Unit = {
                CarSetupSection(state, onEvent)
                InputSection(state, host, onEvent)
                AppearanceSection(state, onEvent)
            }
            val second: @Composable ColumnScope.() -> Unit = {
                SyncSection(state, host, onEvent)
                AdsSection(state, host, onEvent)
                SupportSection(host, crashLog)
                DataSection(state, onEvent)
                AboutSection(host)
            }
            if (wide) {
                Row(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
                ) {
                    Column(Modifier.weight(1f), content = first)
                    Column(Modifier.weight(1f), content = second)
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md)) {
                    first()
                    second()
                }
            }
        }
    }
}

// نتيجة إجراء تُعلن لقارئ الشاشة
@Composable
private fun ResultLine(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        modifier = Modifier.padding(top = Spacing.xs).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

// إعداد السيارة: root، إعدادات مطوّر Android Auto، البطارية، طبقة التصحيح
@Composable
private fun CarSetupSection(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    val c = Oz.colors
    val pkg = LocalContext.current.packageName
    SectionHeader(stringResource(R.string.section_car_setup))
    RivetedCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(DsR.drawable.ic_shield_lock), null, tint = c.ink, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.root_status), style = MaterialTheme.typography.titleMedium, color = c.ink)
                val (text, color) = when (state.rootState) {
                    RootState.GRANTED ->
                        (if (state.accessMode == AccessMode.SHIZUKU) R.string.root_granted_shizuku else R.string.root_granted) to c.success

                    RootState.DENIED -> R.string.root_denied to c.error

                    RootState.UNAVAILABLE -> R.string.root_unavailable to c.error

                    RootState.CHECKING -> R.string.root_checking to c.inkMuted

                    RootState.UNKNOWN -> R.string.root_unknown to c.inkMuted
                }
                ResultLine(stringResource(text), color)
            }
        }
        if (state.accessMode == AccessMode.SHIZUKU) {
            Spacer(Modifier.size(Spacing.sm))
            Text(stringResource(R.string.shizuku_note), style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
        }
        if (state.rootState != RootState.GRANTED) {
            Spacer(Modifier.size(Spacing.sm))
            PillButton(stringResource(R.string.root_grant), {
                onEvent(SettingsEvent.GrantRoot)
            }, enabled = state.rootState != RootState.CHECKING, icon = DsR.drawable.ic_lock_open)
            if (state.rootState == RootState.UNAVAILABLE || state.rootState == RootState.DENIED) {
                val context = LocalContext.current
                Spacer(Modifier.size(Spacing.sm))
                PillButton(stringResource(R.string.shizuku_open), { openShizuku(context) }, icon = DsR.drawable.ic_lock_open)
            }
        }
    }
    Spacer(Modifier.size(Spacing.md))
    val rooted = state.rootState == RootState.GRANTED
    ActionCard(
        icon = DsR.drawable.ic_directions_car,
        title = stringResource(R.string.aa_dev_title),
        message = stringResource(R.string.aa_dev_message),
        action = stringResource(R.string.aa_dev_action),
        enabled = rooted,
        result = state.transient.aaDev,
        doneText = stringResource(R.string.aa_dev_done),
        failText = stringResource(R.string.aa_dev_manual),
    ) { onEvent(SettingsEvent.EnableAndroidAutoDev) }
    Spacer(Modifier.size(Spacing.md))
    ActionCard(
        icon = DsR.drawable.ic_battery_saver,
        title = stringResource(R.string.battery_title),
        message = stringResource(R.string.battery_message),
        action = stringResource(R.string.battery_action),
        enabled = rooted,
        result = state.transient.battery,
        doneText = stringResource(R.string.battery_done),
        failText = stringResource(R.string.root_denied),
    ) { onEvent(SettingsEvent.ExemptBattery(pkg)) }
    Spacer(Modifier.size(Spacing.sm))
    SwitchRow(stringResource(R.string.debug_overlay), state.settings.debugOverlay, {
        onEvent(SettingsEvent.DebugOverlay(it, pkg))
    }, icon = DsR.drawable.ic_speed)
}

@Composable
private fun ActionCard(
    icon: Int,
    title: String,
    message: String,
    action: String,
    enabled: Boolean,
    result: ActionResult,
    doneText: String,
    failText: String,
    onClick: () -> Unit,
) {
    val c = Oz.colors
    RivetedCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, tint = c.ink, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(Spacing.md))
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.ink)
        }
        Spacer(Modifier.size(Spacing.xs))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
        Spacer(Modifier.size(Spacing.sm))
        if (result == ActionResult.RUNNING) {
            MechanicalLoader(action)
        } else {
            PillButton(action, onClick, enabled = enabled, filled = false)
        }
        when (result) {
            ActionResult.DONE -> ResultLine(doneText, c.success)
            ActionResult.FAILED -> ResultLine(failText, c.warning)
            else -> Unit
        }
    }
}

// طرق الإدخال: A وحدها، أو B و/أو C. تفعيل الصوت يطلب إذن الميكروفون بعد شرح السبب
@Composable
private fun InputSection(state: SettingsUiState, host: SettingsHost, onEvent: (SettingsEvent) -> Unit) {
    val scope = rememberCoroutineScope()
    var rationale by rememberSaveable { mutableStateOf(false) }
    var micDenied by rememberSaveable { mutableStateOf(false) }
    val methods = state.settings.inputMethods
    SectionHeader(stringResource(R.string.section_input))
    SwitchRow(stringResource(R.string.input_car_keyboard), InputMethod.CAR_KEYBOARD in methods, {
        onEvent(SettingsEvent.ToggleInput(InputMethod.CAR_KEYBOARD))
    }, DsR.drawable.ic_keyboard)
    SwitchRow(stringResource(R.string.input_phone_keyboard), InputMethod.PHONE_KEYBOARD in methods, {
        onEvent(SettingsEvent.ToggleInput(InputMethod.PHONE_KEYBOARD))
    }, DsR.drawable.ic_smartphone)
    SwitchRow(stringResource(R.string.input_voice), InputMethod.VOICE in methods, { on ->
        if (on && !host.hasMicPermission()) rationale = true else onEvent(SettingsEvent.ToggleInput(InputMethod.VOICE))
    }, DsR.drawable.ic_mic)
    Text(stringResource(R.string.input_rule), style = MaterialTheme.typography.bodySmall, color = Oz.colors.inkMuted)
    if (micDenied) ResultLine(stringResource(R.string.mic_denied), Oz.colors.warning)
    if (rationale) {
        AlertDialog(
            onDismissRequest = { rationale = false },
            icon = { Icon(painterResource(DsR.drawable.ic_mic), null) },
            title = { Text(stringResource(R.string.mic_rationale_title)) },
            text = { Text(stringResource(R.string.mic_rationale_message)) },
            confirmButton = {
                TextButton(onClick = {
                    rationale = false
                    scope.launch {
                        val granted = host.requestMicPermission()
                        micDenied = !granted
                        if (granted) onEvent(SettingsEvent.ToggleInput(InputMethod.VOICE))
                    }
                }) { Text(stringResource(R.string.mic_allow), color = Oz.colors.ink) }
            },
            dismissButton = { TextButton(onClick = { rationale = false }) { Text(stringResource(R.string.cancel), color = Oz.colors.ink) } },
            containerColor = Oz.colors.surface,
        )
    }
}

@Composable
private fun AppearanceSection(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    SectionHeader(stringResource(R.string.section_appearance))
    PillChoice(
        stringResource(R.string.language),
        listOf(
            AppLanguage.SYSTEM to stringResource(R.string.language_system),
            AppLanguage.ARABIC to stringResource(R.string.language_ar),
            AppLanguage.ENGLISH to stringResource(R.string.language_en),
        ),
        state.settings.language,
    ) { onEvent(SettingsEvent.Language(it)) }
    PillChoice(
        stringResource(R.string.theme),
        listOf(
            ThemeMode.SYSTEM to stringResource(R.string.theme_system),
            ThemeMode.LIGHT to stringResource(R.string.theme_light),
            ThemeMode.DARK to stringResource(R.string.theme_dark),
        ),
        state.settings.themeMode,
    ) { onEvent(SettingsEvent.Theme(it)) }
    PillChoice(
        stringResource(R.string.dark_style),
        listOf(DarkStyle.PURE_BLACK to stringResource(R.string.dark_pure), DarkStyle.SOFT_BLACK to stringResource(R.string.dark_soft)),
        state.settings.darkStyle,
    ) { onEvent(SettingsEvent.Dark(it)) }
}

// المزامنة: تفعيل يتطلب ربط Drive، آخر مزامنة، وأخطاء مع زر تصحيح
@Composable
private fun SyncSection(state: SettingsUiState, host: SettingsHost, onEvent: (SettingsEvent) -> Unit) {
    val c = Oz.colors
    val scope = rememberCoroutineScope()
    val res = LocalContext.current.resources
    val connect: () -> Unit = { scope.launch { if (host.connectDrive()) onEvent(SettingsEvent.SyncEnabled(true)) } }
    SectionHeader(stringResource(R.string.section_sync))
    SwitchRow(stringResource(R.string.sync_toggle), state.settings.syncEnabled, { on ->
        if (on) connect() else onEvent(SettingsEvent.SyncEnabled(false))
    }, DsR.drawable.ic_cloud_sync)
    Text(stringResource(R.string.sync_note), style = MaterialTheme.typography.bodySmall, color = c.inkMuted)
    if (!state.settings.syncEnabled) return
    Spacer(Modifier.size(Spacing.sm))
    val last = state.settings.lastSyncAt
    val lastText = if (last == null) {
        stringResource(R.string.sync_never)
    } else {
        stringResource(R.string.sync_last, TimeFormat.relative(res, last, state.now, state.languageTag))
    }
    Text(lastText, style = MaterialTheme.typography.bodyMedium, color = c.ink)
    state.appState.syncError?.let { error ->
        val (msg, fix) = when (error) {
            SyncErrorKind.OFFLINE -> R.string.sync_error_offline to R.string.sync_retry
            SyncErrorKind.AUTH_REVOKED -> R.string.sync_error_auth to R.string.sync_reconnect
            SyncErrorKind.STORAGE_FULL -> R.string.sync_error_storage to R.string.sync_retry
            SyncErrorKind.UPDATE_REQUIRED -> R.string.sync_error_update to null
            SyncErrorKind.OTHER -> R.string.sync_error_other to R.string.sync_retry
        }
        ResultLine(stringResource(msg), c.warning)
        if (fix != null) {
            PillButton(stringResource(fix), if (error == SyncErrorKind.AUTH_REVOKED) connect else ({ onEvent(SettingsEvent.SyncNow) }), filled = false)
        }
    }
    Spacer(Modifier.size(Spacing.sm))
    if (state.transient.syncing) {
        MechanicalLoader(stringResource(R.string.sync_now))
    } else {
        PillButton(stringResource(R.string.sync_now), { onEvent(SettingsEvent.SyncNow) }, icon = DsR.drawable.ic_sync, filled = false)
    }
}

// الإعلان الاختياري بمكافأة: 24 ساعة بلا إعلانات شريطية، محمي بالبوابة الأبوية
@Composable
private fun AdsSection(state: SettingsUiState, host: SettingsHost, onEvent: (SettingsEvent) -> Unit) {
    val scope = rememberCoroutineScope()
    var gate by rememberSaveable { mutableStateOf(false) }
    SectionHeader(stringResource(R.string.section_ads))
    if (state.adFree) {
        Text(
            stringResource(R.string.ads_free_until, TimeFormat.timeOfDay(state.appState.adFreeUntil, state.languageTag)),
            style = MaterialTheme.typography.bodyMedium,
            color = Oz.colors.success,
        )
    } else {
        PillButton(stringResource(R.string.ads_rewarded), { gate = true }, icon = DsR.drawable.ic_ads_click, filled = false)
    }
    if (state.transient.rewardUnavailable) ResultLine(stringResource(R.string.ads_rewarded_unavailable), Oz.colors.warning)
    Text(stringResource(R.string.ads_note), style = MaterialTheme.typography.bodySmall, color = Oz.colors.inkMuted)
    LinkRow(DsR.drawable.ic_policy, stringResource(R.string.ads_privacy), host::openAdPrivacyOptions)
    if (gate) {
        ParentalGateDialog(onPassed = {
            gate = false
            scope.launch { onEvent(if (host.showRewardedAd()) SettingsEvent.RewardEarned else SettingsEvent.RewardUnavailable) }
        }, onDismiss = { gate = false })
    }
}

// الدعم: كل رابط خارجي أو مشاركة يمر بالبوابة الأبوية؛ سجل الأعطال لا يُرفق إلا بموافقة
@Composable
private fun SupportSection(host: SettingsHost, crashLog: suspend () -> String) {
    val scope = rememberCoroutineScope()
    var gated by rememberSaveable { mutableStateOf<GatedAction?>(null) }
    var attachLog by rememberSaveable { mutableStateOf(false) }
    SectionHeader(stringResource(R.string.section_support))
    LinkRow(DsR.drawable.ic_share, stringResource(R.string.share_app)) { gated = GatedAction.SHARE }
    LinkRow(DsR.drawable.ic_mail, stringResource(R.string.contact_us)) { gated = GatedAction.CONTACT }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(attachLog, { attachLog = it })
        Text(stringResource(R.string.attach_crash_log), style = MaterialTheme.typography.bodyMedium, color = Oz.colors.ink)
    }
    LinkRow(DsR.drawable.ic_storefront, stringResource(R.string.more_apps)) { gated = GatedAction.MORE_APPS }
    gated?.let { action ->
        ParentalGateDialog(onPassed = {
            gated = null
            when (action) {
                GatedAction.SHARE -> host.shareApp()
                GatedAction.CONTACT -> scope.launch { host.contact(if (attachLog) crashLog() else null) }
                GatedAction.MORE_APPS -> host.openMoreApps()
                GatedAction.PRIVACY -> host.openPrivacyPolicy()
            }
        }, onDismiss = { gated = null })
    }
}

@Composable
private fun LinkRow(icon: Int, text: String, onClick: () -> Unit) {
    PlainItem(Modifier.fillMaxWidth().padding(vertical = Spacing.xxs), onClick = onClick) {
        Icon(painterResource(icon), null, tint = Oz.colors.ink, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(Spacing.md))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Oz.colors.ink, modifier = Modifier.weight(1f))
    }
}

// مسح البيانات: من الهاتف فقط أو من الهاتف وDrive، بعد تأكيد صريح
@Composable
private fun DataSection(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    var confirm by rememberSaveable { mutableStateOf<Boolean?>(null) }
    SectionHeader(stringResource(R.string.section_data))
    LinkRow(DsR.drawable.ic_delete, stringResource(R.string.clear_phone)) { confirm = false }
    if (state.settings.syncEnabled) LinkRow(DsR.drawable.ic_delete, stringResource(R.string.clear_phone_drive)) { confirm = true }
    if (state.transient.cleared) ResultLine(stringResource(R.string.cleared), Oz.colors.success)
    confirm?.let { includeDrive ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            icon = { Icon(painterResource(DsR.drawable.ic_warning), null, tint = Oz.colors.warning) },
            title = { Text(stringResource(R.string.clear_title)) },
            text = { Text(stringResource(R.string.clear_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    onEvent(SettingsEvent.ClearData(includeDrive))
                }) {
                    Text(stringResource(R.string.clear_confirm), color = Oz.colors.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel), color = Oz.colors.ink) } },
            containerColor = Oz.colors.surface,
        )
    }
}

@Composable
private fun AboutSection(host: SettingsHost) {
    var gate by rememberSaveable { mutableStateOf(false) }
    SectionHeader(stringResource(R.string.section_about))
    LinkRow(DsR.drawable.ic_policy, stringResource(R.string.privacy)) { gate = true }
    LinkRow(DsR.drawable.ic_description, stringResource(R.string.licenses), host::openLicenses)
    Spacer(Modifier.size(Spacing.md))
    Text(
        stringResource(R.string.version_format, host.versionName),
        style = MaterialTheme.typography.bodySmall,
        color = Oz.colors.inkMuted,
        modifier = Modifier.padding(bottom = Spacing.xl),
    )
    if (gate) {
        ParentalGateDialog(onPassed = {
            gate = false
            host.openPrivacyPolicy()
        }, onDismiss = { gate = false })
    }
}

/** يفتح تطبيق Shizuku إن كان مثبّتًا، وإلا صفحته في المتجر لتثبيته. */
private fun openShizuku(context: android.content.Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
    val intent = launch ?: android.content.Intent(
        android.content.Intent.ACTION_VIEW,
        android.net.Uri.parse("https://play.google.com/store/apps/details?id=$SHIZUKU_PACKAGE"),
    )
    runCatching { context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
