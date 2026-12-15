package com.ozcar.feature.settings.common

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ozcar.designsystem.theme.Borders
import com.ozcar.designsystem.theme.Oz
import com.ozcar.designsystem.theme.PillShape
import com.ozcar.designsystem.theme.Radii
import com.ozcar.designsystem.theme.Spacing

// عنوان قسم: نص صغير بلون مكتوم وعلامة عنوان لقارئ الشاشة
@Composable
internal fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = Oz.colors.inkMuted,
        modifier = modifier.padding(top = Spacing.lg, bottom = Spacing.sm).semantics { heading() },
    )
}

// صف بمفتاح تبديل: الصف كله قابل للنقر (هدف لمس كبير) ويُقرأ كمفتاح واحد
@Composable
internal fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, icon: Int? = null, enabled: Boolean = true) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Spacing.touch)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, tint = Oz.colors.ink, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(Spacing.md))
        }
        Text(title, style = MaterialTheme.typography.bodyLarge, color = Oz.colors.ink, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Oz.colors.accent,
                checkedThumbColor = Oz.colors.onAccent,
                uncheckedBorderColor = Oz.colors.border,
                uncheckedThumbColor = Oz.colors.ink,
                uncheckedTrackColor = Oz.colors.surface,
            ),
        )
    }
}

// مجموعة خيارات على شكل كبسولات متجاورة (لغة، سمة، نمط داكن)
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> PillChoice(label: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val c = Oz.colors
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.ink)
        Spacer(Modifier.size(Spacing.sm))
        // FlowRow حتى تلتف الخيارات على الشاشات الضيقة وبالخط المكبّر 200%
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            options.forEach { (value, text) ->
                val isSelected = value == selected
                Box(
                    Modifier
                        .clip(PillShape)
                        .background(if (isSelected) c.accent else c.surface)
                        .border(Borders.thick, c.border, PillShape)
                        .selectable(isSelected, role = Role.RadioButton) { onSelect(value) }
                        .defaultMinSize(minHeight = Spacing.touch)
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text, style = MaterialTheme.typography.labelLarge, color = if (isSelected) c.onAccent else c.ink)
                }
            }
        }
    }
}

// أيقونة تطبيق تُحمَّل بلا حجب للواجهة، مع مربع فارغ أثناء التحميل
@Composable
internal fun AppIcon(packageName: String, loader: suspend (String) -> Bitmap?, modifier: Modifier = Modifier) {
    var bitmap by remember(packageName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(packageName) { bitmap = loader(packageName) }
    val shape = RoundedCornerShape(Radii.field)
    Box(modifier.size(40.dp).clip(shape).background(Oz.colors.surfaceMuted)) {
        bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp)) }
    }
}
