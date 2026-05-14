package com.jamtime.smswithstyle.data

import kotlinx.coroutines.flow.Flow

/**
 * Pluggable transport. SMS implements this against ContentResolver + SmsManager.
 * A future Email transport would implement the same surface against IMAP/SMTP
 * (or a vendor API) so the UI doesn't need to branch on transport.
 */
interface MessageTransport {
    val kind: Transport

    fun conversations(): Flow<List<Conversation>>

    fun messagesIn(conversationId: Long): Flow<List<Message>>

    suspend fun send(to: List<Address>, body: String, replyToMessageId: Long? = null): Result<Long>

    suspend fun markRead(conversationId: Long)
}
