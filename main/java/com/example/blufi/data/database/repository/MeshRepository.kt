package com.example.blufi.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.blufi.data.database.AppDatabase
import com.example.blufi.data.model.CallLogEntity
import com.example.blufi.data.model.ContactEntity
import com.example.blufi.data.model.GroupEntity
import com.example.blufi.data.model.MessageEntity
import com.example.blufi.data.model.UserEntity
import com.example.blufi.transport.BlufiLocalTransport
import com.example.blufi.transport.BlufiWireMessage
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

class MeshRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.getInstance(context)
    private val callLogDao = database.callLogDao()
    private val userDao = database.userDao()
    private val contactDao = database.contactDao()
    private val messageDao = database.messageDao()
    private val groupDao = database.groupDao()

    fun getCurrentUser(): Flow<UserEntity?> = userDao.getLocalUserFlow()
    fun getAllContacts(): Flow<List<ContactEntity>> = contactDao.getAllContacts()
    fun getAllGroups(): Flow<List<GroupEntity>> = groupDao.getAllGroups()
    fun getAllCalls(): Flow<List<CallLogEntity>> = callLogDao.getAllCalls()
    fun getCallsForThread(threadId: String): Flow<List<CallLogEntity>> = callLogDao.getCallsForThread(threadId)
    fun getMessagesForChat(chatId: String): Flow<List<MessageEntity>> = messageDao.getMessagesForChat(chatId)

    suspend fun getPendingDirectSyncBatch(
        userId: String,
        remoteLastSeen: Long,
        limit: Int = 64
    ): PendingDirectSyncBatch? = withContext(Dispatchers.IO) {
        val contact = contactDao.getContactByUserId(userId) ?: return@withContext null
        val messages = messageDao.getPendingOutgoingMessagesAfter(
            chatId = contact.id,
            remoteLastSeen = remoteLastSeen,
            limit = limit
        )
        if (messages.isEmpty()) null else PendingDirectSyncBatch(contact, messages)
    }

    suspend fun registerLocalUser(
        name: String,
        userId: String,
        profilePic: String?
    ): UserEntity = withContext(Dispatchers.IO) {
        val localUser = UserEntity(
            name = name.trim(),
            userId = userId.ifBlank { generateUserId(name) },
            profilePic = profilePic
        )
        userDao.upsertUser(localUser)
        ensureSeedContacts()
        ensureSeedGroups()
        localUser
    }

    suspend fun ensureSeedContacts() = withContext(Dispatchers.IO) {
        if (contactDao.countContacts() > 0) return@withContext
        contactDao.insertContacts(
            listOf(
                ContactEntity(
                    id = "c1",
                    userId = "BLU-4821Q",
                    name = "Amina Noor Rahman",
                    customName = "Amina",
                    transportLabel = "Bluetooth",
                    isNearby = true,
                    lastMsg = "Ready for offline group chat.",
                    lastMsgTime = System.currentTimeMillis() - 8 * 60_000,
                    unreadCount = 2
                ),
                ContactEntity(
                    id = "c2",
                    userId = "BLU-5198P",
                    name = "Khaled Sami Nassar",
                    customName = "Khaled",
                    transportLabel = "Wi-Fi Direct",
                    isNearby = true,
                    lastMsg = "We can create the school group now.",
                    lastMsgTime = System.currentTimeMillis() - 24 * 60_000,
                    unreadCount = 1
                ),
                ContactEntity(
                    id = "c3",
                    userId = "BLU-6634T",
                    name = "Leila Mariam Hassan",
                    customName = "Leila",
                    transportLabel = "Bluetooth",
                    isNearby = false,
                    lastMsg = "Voice notes are stored locally.",
                    lastMsgTime = System.currentTimeMillis() - 66 * 60_000
                ),
                ContactEntity(
                    id = "c4",
                    userId = "BLU-7712K",
                    name = "Omar Youssef Adel",
                    customName = "Omar",
                    transportLabel = "Wi-Fi Direct",
                    isNearby = true,
                    lastMsg = "Search now shows transport type.",
                    lastMsgTime = System.currentTimeMillis() - 5 * 60 * 60_000
                )
            )
        )
    }

    suspend fun addOrUpdateContact(contact: ContactEntity) = withContext(Dispatchers.IO) {
        val existing = contactDao.getContactById(contact.id)
        contactDao.insertContacts(
            listOf(
                if (existing == null) {
                    contact
                } else {
                    existing.copy(
                        name = contact.name,
                        customName = contact.customName,
                        userId = contact.userId,
                        transportLabel = contact.transportLabel,
                        isNearby = contact.isNearby,
                        endpointHost = contact.endpointHost ?: existing.endpointHost,
                        endpointPort = contact.endpointPort.takeIf { it > 0 } ?: existing.endpointPort,
                        endpointHosts = mergePipeValues(existing.endpointHosts, contact.endpointHosts),
                        bluetoothAddress = contact.bluetoothAddress ?: existing.bluetoothAddress,
                        publicKey = contact.publicKey ?: existing.publicKey,
                        profilePic = contact.profilePic ?: existing.profilePic
                    )
                }
            )
        )
    }

    suspend fun updateContactEndpoint(
        userId: String,
        endpointHost: String,
        endpointPort: Int,
        transportLabel: String,
        isNearby: Boolean,
        displayName: String? = null,
        publicKey: String? = null
    ) = withContext(Dispatchers.IO) {
        val existing = contactDao.getContactByUserId(userId)
        val base = existing ?: ContactEntity(
            id = directContactIdFor(userId, transportLabel),
            userId = userId,
            name = displayName?.takeIf { it.isNotBlank() } ?: userId,
            customName = displayName?.takeIf { it.isNotBlank() },
            transportLabel = transportLabel,
            isNearby = isNearby,
            lastMsg = "Ready to chat on blufi.",
            lastMsgTime = System.currentTimeMillis()
        )
        contactDao.insertContacts(
            listOf(
                base.copy(
                    name = displayName?.takeIf { it.isNotBlank() } ?: base.name,
                    customName = base.customName ?: displayName?.takeIf { it.isNotBlank() },
                    userId = userId,
                    endpointHost = endpointHost,
                    endpointPort = endpointPort,
                    endpointHosts = mergePipeValues(base.endpointHosts, endpointHost),
                    transportLabel = transportLabel,
                    isNearby = isNearby,
                    publicKey = publicKey ?: base.publicKey
                )
            )
        )
    }

    suspend fun ensureSeedGroups() = withContext(Dispatchers.IO) {
        if (database.groupDao().getGroupById("group_school_mesh") != null) return@withContext
        groupDao.insertGroup(
            GroupEntity(
                id = "group_school_mesh",
                name = "School Mesh",
                memberIds = "c1|c2|c3|c4",
                memberNames = "Amina|Khaled|Leila|Omar",
                lastMsg = "Welcome to the offline school group.",
                lastMsgTime = System.currentTimeMillis() - 12 * 60_000,
                unreadCount = 1
            )
        )
    }

    suspend fun createGroup(name: String, members: List<ContactEntity>): GroupEntity = withContext(Dispatchers.IO) {
        val group = GroupEntity(
            id = "group_" + UUID.randomUUID(),
            name = name.trim(),
            memberIds = members.joinToString("|") { it.id },
            memberNames = members.joinToString("|") { it.customName ?: it.name },
            lastMsg = "Group created",
            lastMsgTime = System.currentTimeMillis()
        )
        groupDao.insertGroup(group)
        group
    }

    suspend fun sendMessage(message: MessageEntity) = withContext(Dispatchers.IO) {
        database.withTransaction {
            messageDao.insertMessage(message)
            val summary = message.summaryText()

            if (message.chatId.startsWith("group_")) {
                groupDao.getGroupById(message.chatId)?.let { group ->
                    groupDao.updateGroup(
                        group.copy(
                            lastMsg = summary,
                            lastMsgTime = message.timestamp
                        )
                    )
                }
            } else {
                contactDao.getContactById(message.chatId)?.let { contact ->
                    contactDao.updateContact(
                        contact.copy(
                            lastMsg = summary,
                            lastMsgTime = message.timestamp
                        )
                    )
                }
            }
        }
    }

    suspend fun updateMessageStatus(messageId: String, status: String) = withContext(Dispatchers.IO) {
        messageDao.updateMessageStatus(messageId, status)
    }

    suspend fun bindIncomingBinaryAsset(messageId: String, mediaUrl: String, mediaSize: Long) = withContext(Dispatchers.IO) {
        messageDao.updateMessageMedia(messageId, mediaUrl, mediaSize)
    }

    suspend fun receiveRemoteMessage(
        wireMessage: BlufiWireMessage,
        remoteHost: String
    ) = withContext(Dispatchers.IO) {
        val mediaUrl = saveIncomingMedia(wireMessage)
        database.withTransaction {
            val existingContact = contactDao.getContactByUserId(wireMessage.senderId)
            if (!existingContact?.publicKey.isNullOrBlank() &&
                !wireMessage.senderPublicKey.isNullOrBlank() &&
                existingContact?.publicKey != wireMessage.senderPublicKey
            ) {
                return@withTransaction
            }
            val contactId = existingContact?.id ?: directContactIdFor(wireMessage.senderId, "Wi-Fi Direct")
            val chatId = if (wireMessage.isGroupMessage) {
                ensureIncomingGroup(wireMessage, contactId)
            } else {
                contactId
            }
            val message = MessageEntity(
                id = wireMessage.id,
                chatId = chatId,
                senderId = wireMessage.senderId,
                senderName = wireMessage.senderName,
                text = wireMessage.text,
                timestamp = wireMessage.timestamp,
                status = "SENT",
                isMine = false,
                type = wireMessage.messageType,
                mediaUrl = mediaUrl,
                mediaName = wireMessage.mediaName,
                mediaSize = wireMessage.mediaSize,
                latitude = wireMessage.latitude,
                longitude = wireMessage.longitude,
                locationLabel = wireMessage.locationLabel,
                pollOptions = wireMessage.pollOptions.joinToString("|")
            )
            messageDao.insertMessage(message)
            val summary = message.summaryText()
            val endpointPort = wireMessage.senderPort.takeIf { it > 0 } ?: BlufiLocalTransport.TCP_PORT
            val isBluetooth = remoteHost.startsWith("bt:")
            val remoteBluetoothAddress = remoteHost.removePrefix("bt:").takeIf { isBluetooth && it.isNotBlank() }
            val remoteEndpointHost = remoteHost.takeUnless { isBluetooth || it.isBlank() }

            val updatedContact = (existingContact ?: ContactEntity(
                id = contactId,
                userId = wireMessage.senderId,
                name = wireMessage.senderName,
                customName = wireMessage.senderName.substringBefore(" "),
                transportLabel = "Wi-Fi Direct",
                isNearby = true
            )).copy(
                name = wireMessage.senderName,
                userId = wireMessage.senderId,
                transportLabel = if (isBluetooth) "Bluetooth" else "Wi-Fi Direct",
                isNearby = true,
                endpointHost = remoteEndpointHost ?: existingContact?.endpointHost,
                endpointPort = if (remoteEndpointHost != null) endpointPort else existingContact?.endpointPort ?: 0,
                endpointHosts = if (remoteEndpointHost != null) mergePipeValues(existingContact?.endpointHosts.orEmpty(), remoteEndpointHost) else existingContact?.endpointHosts.orEmpty(),
                bluetoothAddress = remoteBluetoothAddress ?: existingContact?.bluetoothAddress,
                publicKey = wireMessage.senderPublicKey ?: existingContact?.publicKey,
                lastMsg = if (wireMessage.isGroupMessage) existingContact?.lastMsg.orEmpty() else summary,
                lastMsgTime = if (wireMessage.isGroupMessage) existingContact?.lastMsgTime ?: wireMessage.timestamp else wireMessage.timestamp,
                unreadCount = if (wireMessage.isGroupMessage) existingContact?.unreadCount ?: 0 else (existingContact?.unreadCount ?: 0) + 1
            )
            contactDao.insertContacts(listOf(updatedContact))

            if (wireMessage.isGroupMessage) {
                groupDao.getGroupById(chatId)?.let { group ->
                    groupDao.updateGroup(
                        group.copy(
                            lastMsg = summary,
                            lastMsgTime = wireMessage.timestamp,
                            unreadCount = group.unreadCount + 1
                        )
                    )
                }
            }
        }
    }

    suspend fun markMessageSeen(messageId: String, viewerNames: List<String>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val current = messageDao.getMessageById(messageId)?.seenBy
                .orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            val merged = (current + viewerNames).distinct()
            messageDao.updateSeenBy(messageId, "SEEN", merged.joinToString(", "))
        }
    }

    suspend fun voteOnPoll(messageId: String, optionIndex: Int, voterName: String) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val message = messageDao.getMessageById(messageId) ?: return@withTransaction
            val votes = decodePollVotes(message.pollVotes).toMutableMap()

            votes.keys.forEach { key ->
                votes[key] = votes[key].orEmpty().filterNot { it == voterName }
            }
            val updated = votes[optionIndex].orEmpty().toMutableList()
            updated += voterName
            votes[optionIndex] = updated.distinct()
            messageDao.updatePollVotes(messageId, encodePollVotes(votes))
        }
    }

    suspend fun addCallLog(call: CallLogEntity) = withContext(Dispatchers.IO) {
        callLogDao.insertCall(call)
    }

    private fun generateUserId(name: String): String {
        val compact = name.filter { it.isLetterOrDigit() }.uppercase(Locale.getDefault())
        val suffix = (compact + UUID.randomUUID().toString().replace("-", "")).takeLast(5)
        return "BLU-$suffix"
    }

    private fun directContactIdFor(userId: String, transportLabel: String): String {
        return "contact_" + UUID.nameUUIDFromBytes("$userId|$transportLabel".toByteArray()).toString()
    }

    private suspend fun ensureIncomingGroup(wireMessage: BlufiWireMessage, senderContactId: String): String {
        val groupId = wireMessage.threadId?.takeIf { it.startsWith("group_") }
            ?: "group_" + UUID.nameUUIDFromBytes("${wireMessage.threadName}|${wireMessage.senderId}".toByteArray()).toString()
        val groupName = wireMessage.threadName?.takeIf { it.isNotBlank() } ?: "blufi group"
        val existing = groupDao.getGroupById(groupId)
        if (existing == null) {
            groupDao.insertGroup(
                GroupEntity(
                    id = groupId,
                    name = groupName,
                    memberIds = senderContactId,
                    memberNames = wireMessage.senderName,
                    lastMsg = wireMessage.text,
                    lastMsgTime = wireMessage.timestamp
                )
            )
        } else {
            val memberIds = existing.memberIds.split("|").filter { it.isNotBlank() }.toMutableList()
            val memberNames = existing.memberNames.split("|").filter { it.isNotBlank() }.toMutableList()
            if (senderContactId !in memberIds) memberIds += senderContactId
            if (wireMessage.senderName !in memberNames) memberNames += wireMessage.senderName
            groupDao.updateGroup(
                existing.copy(
                    name = groupName,
                    memberIds = memberIds.joinToString("|"),
                    memberNames = memberNames.joinToString("|")
                )
            )
        }
        return groupId
    }

    private fun saveIncomingMedia(wireMessage: BlufiWireMessage): String? {
        val encoded = wireMessage.mediaBytesBase64?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            val directory = File(appContext.filesDir, "received_media").apply { mkdirs() }
            val safeName = wireMessage.mediaName
                ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
                ?.takeIf { it.isNotBlank() }
                ?: "${wireMessage.id}.${defaultExtension(wireMessage.messageType)}"
            val target = File(directory, "${wireMessage.id}_$safeName")
            target.writeBytes(bytes)
            Uri.fromFile(target).toString()
        }.getOrNull()
    }

    private fun defaultExtension(type: String): String {
        return when (type) {
            "image" -> "jpg"
            "mp3", "voice" -> "m4a"
            else -> "bin"
        }
    }

    private fun mergePipeValues(existing: String, incoming: String): String {
        return (existing.split("|") + incoming.split("|"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("|")
    }

    private fun MessageEntity.summaryText(): String {
        return when (type) {
            "image" -> "Photo"
            "file" -> mediaName ?: "File"
            "mp3" -> mediaName ?: "Audio"
            "voice" -> "Voice note"
            "location" -> locationLabel ?: "Location"
            "poll" -> "Poll: $text"
            else -> text
        }
    }

    private fun encodePollVotes(votes: Map<Int, List<String>>): String {
        return votes.entries
            .sortedBy { it.key }
            .joinToString("|") { "${it.key}:${it.value.joinToString("&")}" }
    }

    private fun decodePollVotes(raw: String): Map<Int, List<String>> {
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
}

data class PendingDirectSyncBatch(
    val contact: ContactEntity,
    val messages: List<MessageEntity>
)
