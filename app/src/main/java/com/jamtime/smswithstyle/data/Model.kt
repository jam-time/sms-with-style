package com.jamtime.smswithstyle.data

/**
 * Transport that delivered (or will deliver) a message. SMS is implemented now;
 * EMAIL is a placeholder so the rest of the app can stay transport-agnostic.
 */
enum class Transport { SMS, MMS, EMAIL }

/**
 * Direction the message moved relative to the user.
 */
enum class Direction { INCOMING, OUTGOING }

/**
 * A logical address on a transport: a phone number for SMS/MMS, an RFC-5322
 * email address for EMAIL. Kept as a sealed type so each transport can carry
 * its own display rules without leaking specifics across layers.
 */
sealed class Address {
    abstract val transport: Transport
    abstract val raw: String

    data class Phone(override val raw: String) : Address() {
        override val transport = Transport.SMS
    }
    data class Email(override val raw: String) : Address() {
        override val transport = Transport.EMAIL
    }

    companion object {
        fun of(raw: String): Address =
            if (raw.contains('@')) Email(raw) else Phone(raw)
    }
}

data class Conversation(
    val id: Long,
    val transport: Transport,
    val participants: List<Address>,
    val snippet: String,
    val unread: Int,
    val lastTimestamp: Long,
    val displayName: String,
)

data class Message(
    val id: Long,
    val conversationId: Long,
    val transport: Transport,
    val direction: Direction,
    val from: Address,
    val body: String,
    val timestamp: Long,
    val replyToMessageId: Long? = null,
)
