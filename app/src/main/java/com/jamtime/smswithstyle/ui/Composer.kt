package com.jamtime.smswithstyle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

/**
 * Composer with markdown shortcuts. Wrapping handles selection-aware insertion
 * (toggle around a selection, or insert placeholders if nothing is selected).
 */
@Composable
fun Composer(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    replyContext: ReplyContext?,
    onClearReply: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showLinkDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (replyContext != null) {
            ReplyChip(replyContext, onClearReply)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            FormatButton(Icons.Outlined.FormatBold, "Bold") {
                onValueChange(wrap(value, "**", "**", "bold"))
            }
            FormatButton(Icons.Outlined.FormatItalic, "Italic") {
                onValueChange(wrap(value, "*", "*", "italic"))
            }
            FormatButton(Icons.Outlined.Code, "Code") {
                onValueChange(wrap(value, "`", "`", "code"))
            }
            FormatButton(Icons.Outlined.FormatQuote, "Quote") {
                onValueChange(prefixLine(value, "> "))
            }
            FormatButton(Icons.Outlined.Link, "Link") {
                showLinkDialog = true
            }
        }
        Row(
            verticalAlignment = androidx.compose.ui.Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message — markdown supported") },
                maxLines = 6,
            )
            FilledIconButton(onClick = onSend, enabled = value.text.isNotBlank()) {
                Icon(Icons.Filled.Send, contentDescription = "Send")
            }
        }
    }

    if (showLinkDialog) {
        LinkDialog(
            initialText = value.text.substring(value.selection.min, value.selection.max),
            onDismiss = { showLinkDialog = false },
            onConfirm = { label, url ->
                onValueChange(insertLink(value, label, url))
                showLinkDialog = false
            },
        )
    }
}

@Composable
private fun FormatButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = label)
    }
}

@Composable
private fun ReplyChip(reply: ReplyContext, onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Text(
                text = "↩  ${reply.previewText.take(80)}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        TextButton(onClick = onClear) { Text("Clear") }
    }
}

@Composable
private fun LinkDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onConfirm: (label: String, url: String) -> Unit,
) {
    var label by remember { mutableStateOf(initialText) }
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Link text") },
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL") },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = url.isNotBlank(),
                onClick = { onConfirm(label.ifBlank { url }, url) },
            ) { Text("Insert") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

data class ReplyContext(
    val messageId: Long,
    val previewText: String,
)

private fun wrap(v: TextFieldValue, open: String, close: String, placeholder: String): TextFieldValue {
    val sel = v.selection
    val text = v.text
    val (start, end) = sel.min to sel.max
    return if (start == end) {
        val newText = text.substring(0, start) + "$open$placeholder$close" + text.substring(end)
        val newStart = start + open.length
        v.copy(
            text = newText,
            selection = TextRange(newStart, newStart + placeholder.length),
        )
    } else {
        val selected = text.substring(start, end)
        val newText = text.substring(0, start) + "$open$selected$close" + text.substring(end)
        v.copy(
            text = newText,
            selection = TextRange(start + open.length, end + open.length),
        )
    }
}

private fun prefixLine(v: TextFieldValue, prefix: String): TextFieldValue {
    val text = v.text
    val caret = v.selection.min
    val lineStart = text.lastIndexOf('\n', (caret - 1).coerceAtLeast(0)).let {
        if (it == -1) 0 else it + 1
    }
    val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
    return v.copy(
        text = newText,
        selection = TextRange(v.selection.start + prefix.length, v.selection.end + prefix.length),
    )
}

private fun insertLink(v: TextFieldValue, label: String, url: String): TextFieldValue {
    val sel = v.selection
    val (start, end) = sel.min to sel.max
    val md = "[$label]($url)"
    val newText = v.text.substring(0, start) + md + v.text.substring(end)
    val pos = start + md.length
    return v.copy(text = newText, selection = TextRange(pos, pos))
}
