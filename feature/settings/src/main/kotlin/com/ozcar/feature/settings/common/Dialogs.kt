package com.ozcar.feature.settings.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.ozcar.core.domain.policy.ParentalGate
import com.ozcar.designsystem.theme.Oz
import com.ozcar.designsystem.theme.Spacing
import com.ozcar.feature.settings.R

/**
 * البوابة الأبوية: سؤال جمع بسيط قبل أي رابط خارجي أو مشاركة أو تواصل.
 * الأرقام لاتينية دائمًا، ولوحة الإدخال رقمية.
 */
@Composable
fun ParentalGateDialog(onPassed: () -> Unit, onDismiss: () -> Unit) {
    val question = remember { ParentalGate().next() }
    var answer by rememberSaveable { mutableStateOf("") }
    var wrong by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gate_title)) },
        text = {
            Column {
                Text(stringResource(R.string.gate_question, TimeFormat.number(question.a), TimeFormat.number(question.b)))
                Spacer(Modifier.size(Spacing.sm))
                OutlinedTextField(
                    value = answer,
                    onValueChange = {
                        answer = it.filter(Char::isDigit).take(3)
                        wrong = false
                    },
                    label = { Text(stringResource(R.string.gate_answer)) },
                    isError = wrong,
                    supportingText = { if (wrong) Text(stringResource(R.string.gate_wrong), color = Oz.colors.error) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (question.isCorrect(answer)) onPassed() else wrong = true }) {
                Text(stringResource(R.string.gate_continue), color = Oz.colors.ink)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Oz.colors.ink) } },
        containerColor = Oz.colors.surface,
    )
}

/** قائمة اختصارات لوحة المفاتيح (Ctrl + /). */
@Composable
fun ShortcutsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.shortcuts_title)) },
        text = {
            Column {
                listOf(R.string.shortcut_new, R.string.shortcut_search, R.string.shortcut_back, R.string.shortcut_list).forEach {
                    Text(stringResource(it), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close), color = Oz.colors.ink) } },
        containerColor = Oz.colors.surface,
    )
}
