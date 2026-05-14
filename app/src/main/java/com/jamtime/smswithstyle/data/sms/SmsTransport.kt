package com.jamtime.smswithstyle.data.sms

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.telephony.SmsManager
import com.jamtime.smswithstyle.data.Address
import com.jamtime.smswithstyle.data.Conversation
import com.jamtime.smswithstyle.data.Direction
import com.jamtime.smswithstyle.data.Message
import com.jamtime.smswithstyle.data.MessageTransport
import com.jamtime.smswithstyle.data.Transport
import com.jamtime.smswithstyle.data.local.ReplyLinkDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

class SmsTransport(
    private val context: Context,
    private val replyLinks: ReplyLinkDao,
) : MessageTransport {

    override val kind = Transport.SMS

    override fun conversations(): Flow<List<Conversation>> = observe(
        Telephony.MmsSms.CONTENT_CONVERSATIONS_URI,
        ::loadConversations,
    )

    override fun messagesIn(conversationId: Long): Flow<List<Message>> = observe(
        Telephony.MmsSms.CONTENT_CONVERSATIONS_URI,
    ) { loadMessages(conversationId) }

    override suspend fun send(
        to: List<Address>,
        body: String,
        replyToMessageId: Long?,
    ): Result<Long> = runCatching {
        val recipients = to.map { it.raw }.filter { it.isNotBlank() }
        check(recipients.isNotEmpty()) { "No recipients" }
        val sm = smsManager()
        val ts = System.currentTimeMillis()
        var lastInserted = -1L
        recipients.forEach { addr ->
            val parts = sm.divideMessage(body)
            if (parts.size <= 1) {
                sm.sendTextMessage(addr, null, body, null, null)
            } else {
                sm.sendMultipartTextMessage(addr, null, parts, null, null)
            }
            lastInserted = persistOutgoing(addr, body, ts)
            if (replyToMessageId != null && lastInserted > 0) {
                replyLinks.upsert(lastInserted, replyToMessageId)
            }
        }
        lastInserted
    }

    override suspend fun markRead(conversationId: Long) {
        val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
        context.contentResolver.update(
            Telephony.Sms.CONTENT_URI,
            values,
            "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
            arrayOf(conversationId.toString()),
        )
    }

    private fun smsManager(): SmsManager =
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }

    private fun persistOutgoing(address: String, body: String, ts: Long): Long {
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, ts)
            put(Telephony.Sms.DATE_SENT, ts)
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
        }
        val uri = context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
        return uri?.lastPathSegment?.toLongOrNull() ?: -1L
    }

    @SuppressLint("Range")
    private fun loadConversations(): List<Conversation> {
        val out = mutableListOf<Conversation>()
        val projection = arrayOf(
            Telephony.Sms.Conversations.THREAD_ID,
            Telephony.Sms.Conversations.MESSAGE_COUNT,
            Telephony.Sms.Conversations.SNIPPET,
        )
        context.contentResolver.query(
            Telephony.Sms.Conversations.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val threadId = c.getLong(c.getColumnIndex(Telephony.Sms.Conversations.THREAD_ID))
                val snippet = c.getString(c.getColumnIndex(Telephony.Sms.Conversations.SNIPPET)) ?: ""
                val (addresses, last, unread) = threadMeta(threadId)
                val participants = addresses.map { Address.Phone(it) }
                out += Conversation(
                    id = threadId,
                    transport = Transport.SMS,
                    participants = participants,
                    snippet = snippet,
                    unread = unread,
                    lastTimestamp = last,
                    displayName = addresses.joinToString(", "),
                )
            }
        }
        return out
    }

    @SuppressLint("Range")
    private fun threadMeta(threadId: Long): Triple<List<String>, Long, Int> {
        val addresses = linkedSetOf<String>()
        var last = 0L
        var unread = 0
        context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.DATE, Telephony.Sms.READ),
            "${Telephony.Sms.THREAD_ID} = ?",
            arrayOf(threadId.toString()),
            "${Telephony.Sms.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val a = c.getString(c.getColumnIndex(Telephony.Sms.ADDRESS))
                if (!a.isNullOrBlank()) addresses += a
                val d = c.getLong(c.getColumnIndex(Telephony.Sms.DATE))
                if (d > last) last = d
                if (c.getInt(c.getColumnIndex(Telephony.Sms.READ)) == 0) unread++
            }
        }
        return Triple(addresses.toList(), last, unread)
    }

    @SuppressLint("Range")
    private suspend fun loadMessages(threadId: Long): List<Message> {
        val out = mutableListOf<Message>()
        context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
            ),
            "${Telephony.Sms.THREAD_ID} = ?",
            arrayOf(threadId.toString()),
            "${Telephony.Sms.DATE} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(c.getColumnIndex(Telephony.Sms._ID))
                val addr = c.getString(c.getColumnIndex(Telephony.Sms.ADDRESS)) ?: ""
                val body = c.getString(c.getColumnIndex(Telephony.Sms.BODY)) ?: ""
                val date = c.getLong(c.getColumnIndex(Telephony.Sms.DATE))
                val type = c.getInt(c.getColumnIndex(Telephony.Sms.TYPE))
                val incoming = type == Telephony.Sms.MESSAGE_TYPE_INBOX
                out += Message(
                    id = id,
                    conversationId = threadId,
                    transport = Transport.SMS,
                    direction = if (incoming) Direction.INCOMING else Direction.OUTGOING,
                    from = Address.Phone(addr),
                    body = body,
                    timestamp = date,
                    replyToMessageId = replyLinks.replyTargetFor(id),
                )
            }
        }
        return out
    }

    private fun <T> observe(
        uri: Uri,
        loader: suspend () -> T,
    ): Flow<T> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(self: Boolean) {
                trySend(Unit)
            }
        }
        context.contentResolver.registerContentObserver(uri, true, observer)
        trySend(Unit)
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }.let { trigger ->
        kotlinx.coroutines.flow.flow {
            trigger.collect { emit(loader()) }
        }.flowOn(Dispatchers.IO)
    }
}
