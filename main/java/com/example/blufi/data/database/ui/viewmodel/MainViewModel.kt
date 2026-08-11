package com.example.blufi.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.blufi.data.datasource.LocalAppSettings
import com.example.blufi.data.datasource.SettingsDataStore
import com.example.blufi.data.model.CallLogEntity
import com.example.blufi.data.model.ContactEntity
import com.example.blufi.data.model.MessageEntity
import com.example.blufi.data.repository.MeshRepository
import com.example.blufi.transport.P2pSyncEngine
import com.example.blufi.transport.P2pThreadDescriptor
import com.example.blufi.transport.BlufiRemotePeer
import com.example.blufi.transport.BlufiWireMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeshRepository(application)
    private val settings = SettingsDataStore(application)

    init {
        viewModelScope.launch {
            repository.ensureSeedContacts()
            repository.ensureSeedGroups()
        }
    }

    val currentUser: Flow<User?> = repository.getCurrentUser().map { entity ->
        entity?.let { User(it.id, it.name, it.userId, it.profilePic, it.createdAt) }
    }

    val allContacts: Flow<List<Contact>> = repository.getAllContacts().map { entities ->
        entities.map {
            Contact(
                id = it.id,
                userId = it.userId,
                name = it.name,
                customName = it.customName,
                transportLabel = it.transportLabel,
                isNearby = it.isNearby,
                endpointHost = it.endpointHost,
                endpointPort = it.endpointPort,
                endpointHosts = splitPipe(it.endpointHosts),
                bluetoothAddress = it.bluetoothAddress,
                publicKey = it.publicKey,
                profilePic = it.profilePic,
                lastMsg = it.lastMsg,
                lastMsgTime = it.lastMsgTime,
                unreadCount = it.unreadCount,
                isBlocked = it.isBlocked
            )
        }
    }

    val allGroups: Flow<List<Group>> = repository.getAllGroups().map { entities ->
        entities.map {
            Group(
                id = it.id,
                name = it.name,
                memberIds = splitPipe(it.memberIds),
                memberNames = splitPipe(it.memberNames),
                lastMsg = it.lastMsg,
                lastMsgTime = it.lastMsgTime,
                unreadCount = it.unreadCount
            )
        }
    }

    val settingsFlow: Flow<LocalAppSettings> = settings.settingsFlow
    val allCalls: Flow<List<CallLog>> = repository.getAllCalls().map { entities ->
        entities.map {
            CallLog(
                id = it.id,
                threadId = it.threadId,
                threadTitle = it.threadTitle,
                participantNames = splitPipe(it.participantNames),
                startedAt = it.startedAt,
                endedAt = it.endedAt,
                durationSec = it.durationSec
            )
        }
    }

    fun getCallsForThread(threadId: String): Flow<List<CallLog>> {
        return repository.getCallsForThread(threadId).map { entities ->
            entities.map {
                CallLog(
                    id = it.id,
                    threadId = it.threadId,
                    threadTitle = it.threadTitle,
                    participantNames = splitPipe(it.participantNames),
                    startedAt = it.startedAt,
                    endedAt = it.endedAt,
                    durationSec = it.durationSec
                )
            }
        }
    }

    fun getMessagesForChat(chatId: String): Flow<List<Message>> {
        return repository.getMessagesForChat(chatId).map { entities ->
            entities.map {
                Message(
                    id = it.id,
                    chatId = it.chatId,
                    senderId = it.senderId,
                    senderName = it.senderName,
                    text = it.text,
                    timestamp = it.timestamp,
                    status = when (it.status) {
                        "PENDING" -> MessageStatus.PENDING
                        "SENT" -> MessageStatus.SENT
                        else -> MessageStatus.SEEN
                    },
                    isMine = it.isMine,
                    type = it.type,
                    mediaUrl = it.mediaUrl,
                    mediaName = it.mediaName,
                    mediaSize = it.mediaSize,
                    replyToId = it.replyToId,
                    seenBy = splitCsv(it.seenBy),
                    latitude = it.latitude,
                    longitude = it.longitude,
                    locationLabel = it.locationLabel,
                    pollOptions = splitPipe(it.pollOptions),
                    pollVotes = splitPollVotes(it.pollVotes)
                )
            }
        }
    }

    fun registerLocalUser(name: String, userId: String, profilePic: String?) {
        viewModelScope.launch {
            repository.registerLocalUser(name, userId, profilePic)
        }
    }

    fun createGroup(name: String, members: List<Contact>) {
        viewModelScope.launch {
            repository.createGroup(
                name = name,
                members = members.map {
                    ContactEntity(
                        id = it.id,
                        userId = it.userId,
                        name = it.name,
                        customName = it.customName,
                        transportLabel = it.transportLabel,
                        isNearby = it.isNearby,
                        endpointHost = it.endpointHost,
                        endpointPort = it.endpointPort,
                        endpointHosts = it.endpointHosts.joinToString("|"),
                        bluetoothAddress = it.bluetoothAddress,
                        publicKey = it.publicKey,
                        lastMsg = it.lastMsg,
                        lastMsgTime = it.lastMsgTime,
                        unreadCount = it.unreadCount,
                        isBlocked = it.isBlocked
                    )
                }
            )
        }
    }

    fun addContact(
        sourceName: String,
        savedName: String,
        userId: String,
        transportLabel: String,
        isNearby: Boolean,
        profilePic: String? = null,
        endpointHost: String? = null,
        endpointPort: Int = 0,
        endpointHosts: List<String> = emptyList(),
        bluetoothAddress: String? = null,
        publicKey: String? = null
    ) {
        viewModelScope.launch {
            repository.addOrUpdateContact(
                ContactEntity(
                    id = "contact_" + UUID.nameUUIDFromBytes("$userId|$transportLabel".toByteArray()).toString(),
                    userId = userId,
                    name = sourceName,
                    customName = savedName.trim().ifBlank { sourceName.substringBefore(" ") },
                    transportLabel = transportLabel,
                    isNearby = isNearby,
                    endpointHost = endpointHost,
                    endpointPort = endpointPort,
                    endpointHosts = endpointHosts.joinToString("|"),
                    bluetoothAddress = bluetoothAddress,
                    publicKey = publicKey,
                    profilePic = profilePic,
                    lastMsg = "Ready to chat on blufi.",
                    lastMsgTime = System.currentTimeMillis()
                )
            )
        }
    }

    fun updateContactEndpoint(
        userId: String,
        endpointHost: String,
        endpointPort: Int,
        transportLabel: String,
        displayName: String? = null,
        publicKey: String? = null
    ) {
        viewModelScope.launch {
            repository.updateContactEndpoint(
                userId = userId,
                endpointHost = endpointHost,
                endpointPort = endpointPort,
                transportLabel = transportLabel,
                isNearby = true,
                displayName = displayName,
                publicKey = publicKey
            )
        }
    }

    fun sendMessage(message: Message) {
        viewModelScope.launch {
            repository.sendMessage(message.toEntity())
        }
    }

    fun sendMessageAndSync(
        message: Message,
        sender: User,
        recipients: List<Contact>,
        thread: P2pThreadDescriptor,
        syncEngine: P2pSyncEngine
    ) {
        viewModelScope.launch {
            val pendingMessage = message.copy(status = MessageStatus.PENDING)
            repository.sendMessage(pendingMessage.toEntity())
            val delivered = syncEngine.sendMessage(
                message = pendingMessage,
                sender = sender,
                recipients = recipients,
                thread = thread
            )
            repository.updateMessageStatus(
                messageId = pendingMessage.id,
                status = if (delivered) MessageStatus.SENT.name else MessageStatus.PENDING.name
            )
        }
    }

    fun updateMessageStatus(messageId: String, status: MessageStatus) {
        viewModelScope.launch {
            repository.updateMessageStatus(messageId, status.name)
        }
    }

    fun receiveRemoteMessage(wireMessage: BlufiWireMessage, remoteHost: String) {
        viewModelScope.launch {
            repository.receiveRemoteMessage(wireMessage, remoteHost)
        }
    }

    fun syncPendingForPeer(peer: BlufiRemotePeer, sender: User, syncEngine: P2pSyncEngine) {
        if (peer.userId == sender.userId) return
        viewModelScope.launch {
            val batch = repository.getPendingDirectSyncBatch(
                userId = peer.userId,
                remoteLastSeen = peer.remoteSeenLocalTimestamp
            ) ?: return@launch
            val contact = batch.contact.toDomainContact()
            val thread = P2pThreadDescriptor(
                id = contact.id,
                name = contact.displayName,
                isGroup = false
            )
            for (entity in batch.messages) {
                val delivered = syncEngine.sendMessage(
                    message = entity.toDomainMessage().copy(timestamp = System.currentTimeMillis()),
                    sender = sender,
                    recipients = listOf(contact),
                    thread = thread
                )
                repository.updateMessageStatus(
                    messageId = entity.id,
                    status = if (delivered) MessageStatus.SENT.name else MessageStatus.PENDING.name
                )
                if (!delivered) break
            }
        }
    }

    fun bindIncomingBinaryAsset(messageId: String, mediaUrl: String, mediaSize: Long) {
        viewModelScope.launch {
            repository.bindIncomingBinaryAsset(messageId, mediaUrl, mediaSize)
        }
    }

    fun markMessageSeen(messageId: String, viewerNames: List<String>) {
        viewModelScope.launch {
            repository.markMessageSeen(messageId, viewerNames)
        }
    }

    fun voteOnPoll(messageId: String, optionIndex: Int, voterName: String) {
        viewModelScope.launch {
            repository.voteOnPoll(messageId, optionIndex, voterName)
        }
    }

    fun addCallLog(call: CallLog) {
        viewModelScope.launch {
            repository.addCallLog(
                CallLogEntity(
                    id = call.id,
                    threadId = call.threadId,
                    threadTitle = call.threadTitle,
                    participantNames = call.participantNames.joinToString("|"),
                    startedAt = call.startedAt,
                    endedAt = call.endedAt,
                    durationSec = call.durationSec
                )
            )
        }
    }

    fun setDarkMode(enabled: Boolean) = viewModelScope.launch { settings.setDarkMode(enabled) }
    fun setSaveToGallery(enabled: Boolean) = viewModelScope.launch { settings.setSaveToGallery(enabled) }
    fun setShowTransportInSearch(enabled: Boolean) = viewModelScope.launch { settings.setShowTransportInSearch(enabled) }
    fun setAutoScanNearby(enabled: Boolean) = viewModelScope.launch { settings.setAutoScanNearby(enabled) }
    fun setShareProfilePhoto(enabled: Boolean) = viewModelScope.launch { settings.setShareProfilePhoto(enabled) }
    fun setSmoothMotion(enabled: Boolean) = viewModelScope.launch { settings.setSmoothMotion(enabled) }
    fun setKeepScreenOnInCall(enabled: Boolean) = viewModelScope.launch { settings.setKeepScreenOnInCall(enabled) }
}

data class User(
    val id: String,
    val name: String,
    val userId: String,
    val profilePic: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class Contact(
    val id: String,
    val userId: String,
    val name: String,
    val customName: String? = null,
    val transportLabel: String = "Bluetooth",
    val isNearby: Boolean = true,
    val endpointHost: String? = null,
    val endpointPort: Int = 0,
    val endpointHosts: List<String> = emptyList(),
    val bluetoothAddress: String? = null,
    val publicKey: String? = null,
    val profilePic: String? = null,
    val lastMsg: String = "",
    val lastMsgTime: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val isBlocked: Boolean = false
) {
    val displayName get() = customName ?: name
    val canSendLocally get() = (!endpointHost.isNullOrBlank() && endpointPort > 0) || endpointHosts.isNotEmpty() || !bluetoothAddress.isNullOrBlank()
}

data class Group(
    val id: String,
    val name: String,
    val memberIds: List<String>,
    val memberNames: List<String>,
    val lastMsg: String = "",
    val lastMsgTime: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0
) {
    val subtitle get() = "${memberNames.size} members"
}

data class Message(
    val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timestamp: Long,
    val status: MessageStatus,
    val isMine: Boolean,
    val type: String = "text",
    val mediaUrl: String? = null,
    val mediaName: String? = null,
    val mediaSize: Long = 0,
    val replyToId: String? = null,
    val seenBy: List<String> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<Int, List<String>> = emptyMap()
)

enum class MessageStatus { PENDING, SENT, SEEN }

data class CallLog(
    val id: String,
    val threadId: String,
    val threadTitle: String,
    val participantNames: List<String>,
    val startedAt: Long,
    val endedAt: Long,
    val durationSec: Int
)

private fun splitPipe(value: String): List<String> =
    value.split("|").map { it.trim() }.filter { it.isNotBlank() }

private fun splitCsv(value: String): List<String> =
    value.split(",").map { it.trim() }.filter { it.isNotBlank() }

private fun splitPollVotes(raw: String): Map<Int, List<String>> {
    if (raw.isBlank()) return emptyMap()
    return raw.split("|")
        .mapNotNull { chunk ->
            val parts = chunk.split(":")
            val index = parts.firstOrNull()?.toIntOrNull() ?: return@mapNotNull null
            val voters = parts.getOrNull(1).orEmpty()
                .split("&")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            index to voters
        }
        .toMap()
}

private fun encodePollVotes(votes: Map<Int, List<String>>): String {
    return votes.entries
        .sortedBy { it.key }
        .joinToString("|") { "${it.key}:${it.value.joinToString("&")}" }
}

private fun Message.toEntity(): MessageEntity {
    return MessageEntity(
        id = id,
        chatId = chatId,
        senderId = senderId,
        senderName = senderName,
        text = text,
        timestamp = timestamp,
        status = status.name,
        isMine = isMine,
        type = type,
        mediaUrl = mediaUrl,
        mediaName = mediaName,
        mediaSize = mediaSize,
        replyToId = replyToId,
        seenBy = seenBy.joinToString(", "),
        latitude = latitude,
        longitude = longitude,
        locationLabel = locationLabel,
        pollOptions = pollOptions.joinToString("|"),
        pollVotes = encodePollVotes(pollVotes)
    )
}

private fun ContactEntity.toDomainContact(): Contact {
    return Contact(
        id = id,
        userId = userId,
        name = name,
        customName = customName,
        transportLabel = transportLabel,
        isNearby = isNearby,
        endpointHost = endpointHost,
        endpointPort = endpointPort,
        endpointHosts = splitPipe(endpointHosts),
        bluetoothAddress = bluetoothAddress,
        publicKey = publicKey,
        profilePic = profilePic,
        lastMsg = lastMsg,
        lastMsgTime = lastMsgTime,
        unreadCount = unreadCount,
        isBlocked = isBlocked
    )
}

private fun MessageEntity.toDomainMessage(): Message {
    return Message(
        id = id,
        chatId = chatId,
        senderId = senderId,
        senderName = senderName,
        text = text,
        timestamp = timestamp,
        status = when (status) {
            "PENDING" -> MessageStatus.PENDING
            "SENT" -> MessageStatus.SENT
            else -> MessageStatus.SEEN
        },
        isMine = isMine,
        type = type,
        mediaUrl = mediaUrl,
        mediaName = mediaName,
        mediaSize = mediaSize,
        replyToId = replyToId,
        seenBy = splitCsv(seenBy),
        latitude = latitude,
        longitude = longitude,
        locationLabel = locationLabel,
        pollOptions = splitPipe(pollOptions),
        pollVotes = splitPollVotes(pollVotes)
    )
}
