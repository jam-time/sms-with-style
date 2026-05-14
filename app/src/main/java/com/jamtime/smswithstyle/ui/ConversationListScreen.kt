package com.jamtime.smswithstyle.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jamtime.smswithstyle.data.Conversation
import com.jamtime.smswithstyle.ui.vm.ConversationListViewModel
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationListScreen(
    onOpenThread: (Long) -> Unit,
    vm: ConversationListViewModel = viewModel(),
) {
    val items by vm.conversations.collectAsState()
    Scaffold(
        topBar = { TopAppBar(title = { Text("Messages") }) },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            items(items, key = { it.id }) { conv ->
                ConversationRow(conv) { onOpenThread(conv.id) }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun ConversationRow(conv: Conversation, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = conv.displayName.ifBlank { "(no recipient)" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (conv.unread > 0) FontWeight.Bold else FontWeight.Normal,
        )
        MarkdownText(
            source = conv.snippet,
            modifier = Modifier.padding(top = 2.dp),
        )
        Text(
            text = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                .format(Date(conv.lastTimestamp)),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
