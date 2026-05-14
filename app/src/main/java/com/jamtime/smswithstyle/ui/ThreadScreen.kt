package com.jamtime.smswithstyle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jamtime.smswithstyle.data.Direction
import com.jamtime.smswithstyle.data.Message
import com.jamtime.smswithstyle.ui.vm.ThreadViewModel
import com.jamtime.smswithstyle.ui.vm.ThreadViewModelFactory
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadScreen(
    threadId: Long,
    onBack: () -> Unit,
) {
    val vm: ThreadViewModel = viewModel(factory = ThreadViewModelFactory(threadId))
    val messages by vm.messages.collectAsState()
    val title by vm.title.collectAsState()
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var reply by remember { mutableStateOf<ReplyContext?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    LaunchedEffect(threadId) { vm.markRead() }

    fun openLink(url: String) {
        if (url.startsWith("msg://")) {
            val targetId = url.removePrefix("msg://").toLongOrNull() ?: return
            val idx = messages.indexOfFirst { it.id == targetId }
            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
        } else {
            uriHandler.openUri(url)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            Composer(
                value = input,
                onValueChange = { input = it },
                replyContext = reply,
                onClearReply = { reply = null },
                onSend = {
                    val body = buildSendBody(reply, input.text)
                    vm.send(body, reply?.messageId)
                    input = TextFieldValue("")
                    reply = null
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                MessageBubble(
                    message = msg,
                    onLink = ::openLink,
                    onLongPress = {
                        reply = ReplyContext(
                            messageId = msg.id,
                            previewText = msg.body.replace('\n', ' '),
                        )
                    },
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    onLink: (String) -> Unit,
    onLongPress: () -> Unit,
) {
    val isOut = message.direction == Direction.OUTGOING
    val bg = if (isOut) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = if (isOut) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(10.dp),
        ) {
            MarkdownText(source = message.body, onLink = onLink)
            Text(
                text = DateFormat.getTimeInstance(DateFormat.SHORT)
                    .format(Date(message.timestamp)),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

private fun buildSendBody(reply: ReplyContext?, body: String): String {
    if (reply == null) return body
    val quote = reply.previewText.take(60).replace("\n", " ")
    return "> [↩ $quote](msg://${reply.messageId})\n$body"
}
