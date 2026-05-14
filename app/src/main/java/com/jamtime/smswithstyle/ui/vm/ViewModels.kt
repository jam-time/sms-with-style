package com.jamtime.smswithstyle.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jamtime.smswithstyle.App
import com.jamtime.smswithstyle.data.Address
import com.jamtime.smswithstyle.data.Conversation
import com.jamtime.smswithstyle.data.Message
import com.jamtime.smswithstyle.data.MessageTransport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val transport: MessageTransport
    get() = App.instance.sms

class ConversationListViewModel : ViewModel() {
    val conversations: StateFlow<List<Conversation>> =
        transport.conversations()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class ThreadViewModel(private val threadId: Long) : ViewModel() {
    val messages: StateFlow<List<Message>> = transport.messagesIn(threadId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val title: StateFlow<String> = messages.map { ms ->
        ms.firstOrNull()?.from?.raw ?: "Thread $threadId"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun send(body: String, replyTo: Long?) = viewModelScope.launch {
        val first = messages.value.firstOrNull() ?: return@launch
        transport.send(listOf(first.from), body, replyTo)
    }

    fun markRead() = viewModelScope.launch { transport.markRead(threadId) }
}

class ThreadViewModelFactory(private val threadId: Long) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ThreadViewModel(threadId) as T
}

class NewMessageViewModel : ViewModel() {
    val draftRecipient = MutableStateFlow("")
    val draftBody = MutableStateFlow("")

    fun send() = viewModelScope.launch {
        val to = draftRecipient.value.trim()
        val body = draftBody.value
        if (to.isBlank() || body.isBlank()) return@launch
        transport.send(listOf(Address.of(to)), body, null)
        draftBody.value = ""
    }
}
