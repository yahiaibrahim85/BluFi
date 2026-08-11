package com.example.blufi.transport

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import com.example.blufi.ui.viewmodel.Contact
import com.example.blufi.ui.viewmodel.Message
import com.example.blufi.ui.viewmodel.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class P2pThreadDescriptor(
    val id: String,
    val name: String,
    val isGroup: Boolean
)

class P2pSyncEngine(
    context: Context,
    private val transport: BlufiLocalTransport
) {
    private val appContext = context.applicationContext

    suspend fun sendMessage(
        message: Message,
        sender: User,
        recipients: List<Contact>,
        thread: P2pThreadDescriptor
    ): Boolean = withContext(Dispatchers.IO) {
        val reachableRecipients = recipients.distinctBy { it.userId }
        if (reachableRecipients.isEmpty()) return@withContext false

        var delivered = false
        reachableRecipients.forEach { recipient ->
            val wire = message.toWireMessage(
                sender = sender,
                recipient = recipient,
                thread = thread,
                senderPort = transport.currentEndpoint()?.port ?: BlufiLocalTransport.TCP_PORT
            )
            var tcpDelivered = false
            recipient.endpointCandidates().forEach hosts@{ host ->
                if (tcpDelivered) return@hosts
                val metadataDelivered = transport.sendWireMessage(
                    targetHost = host,
                    port = recipient.endpointPort.takeIf { it > 0 } ?: BlufiLocalTransport.TCP_PORT,
                    message = wire.message
                )
                if (metadataDelivered) {
                    tcpDelivered = wire.binaryPayload?.let { payload ->
                        appContext.contentResolver.openInputStream(payload.uri)?.use { input ->
                            transport.sendBinaryAsset(
                                targetHost = host,
                                token = payload.token,
                                input = input,
                                size = payload.size,
                                sha256Base64 = payload.sha256Base64
                            )
                        } ?: false
                    } ?: true
                }
            }
            val bluetoothDelivered = if (tcpDelivered) {
                false
            } else {
                sendBluetoothFallback(recipient, wire.message, thread)
            }
            delivered = delivered || tcpDelivered || bluetoothDelivered
        }
        delivered
    }

    private suspend fun sendBluetoothFallback(
        recipient: Contact,
        wireMessage: BlufiWireMessage,
        thread: P2pThreadDescriptor
    ): Boolean {
        val specificAddress = recipient.bluetoothAddress
        return when {
            !specificAddress.isNullOrBlank() -> {
                val messageForAddress = if (recipient.userId == deriveUserIdFromBluetoothAddress(specificAddress)) {
                    wireMessage.copy(recipientId = null)
                } else {
                    wireMessage
                }
                transport.sendBluetoothMessage(specificAddress, messageForAddress)
            }

            !thread.isGroup -> transport.sendBluetoothToBondedDevices(wireMessage)
            else -> false
        }
    }

    private suspend fun Message.toWireMessage(
        sender: User,
        recipient: Contact,
        thread: P2pThreadDescriptor,
        senderPort: Int
    ): WireBuildResult {
        val mediaPayload = readMediaPayload(this)
        val wire = BlufiWireMessage(
            id = id,
            senderId = sender.userId,
            senderName = sender.name,
            recipientId = recipient.userId.takeUnless { thread.isGroup },
            senderPort = senderPort,
            threadId = thread.id.takeIf { thread.isGroup },
            threadName = thread.name.takeIf { thread.isGroup },
            isGroupMessage = thread.isGroup,
            text = text,
            timestamp = timestamp,
            messageType = type,
            mediaName = mediaName,
            mediaSize = mediaPayload?.size ?: mediaSize,
            mediaMime = mediaPayload?.mimeType ?: mediaPayload?.binary?.mimeType,
            mediaBytesBase64 = mediaPayload?.inlineBase64,
            latitude = latitude,
            longitude = longitude,
            locationLabel = locationLabel,
            pollOptions = pollOptions,
            hasBinaryPayload = mediaPayload?.binary != null,
            binaryToken = mediaPayload?.binary?.token,
            binarySize = mediaPayload?.binary?.size ?: 0L,
            mediaSha256 = mediaPayload?.binary?.sha256Base64 ?: mediaPayload?.inlineSha256Base64
        )
        return WireBuildResult(wire, mediaPayload?.binary)
    }

    private fun Contact.endpointCandidates(): List<String> {
        val hosts = mutableListOf<String>()
        endpointHost?.takeIf { it.isNotBlank() }?.let { hosts += it }
        hosts += endpointHosts
        if (transportLabel.contains("Wi-Fi", ignoreCase = true) || hosts.any { it.startsWith("192.168.49.") }) {
            hosts += BlufiLocalTransport.WIFI_DIRECT_GROUP_OWNER_HOST
        }
        return hosts
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun readMediaPayload(message: Message): MediaPayload? {
        val uri = message.mediaUrl?.takeIf { it.isNotBlank() } ?: return null
        if (message.type !in setOf("image", "file", "mp3", "voice")) return null

        return runCatching {
            val parsed = Uri.parse(uri)
            val mimeType = appContext.contentResolver.getType(parsed)
            val resolvedSize = resolveMediaSize(parsed, message.mediaSize) ?: return@runCatching null
            if (resolvedSize !in 1..MAX_BINARY_MEDIA_BYTES) return@runCatching null
            if (resolvedSize <= MAX_INLINE_MEDIA_BYTES) {
                val bytes = appContext.contentResolver.openInputStream(parsed)?.use { it.readBytes() } ?: return@runCatching null
                if (bytes.size.toLong() > MAX_INLINE_MEDIA_BYTES) return@runCatching null
                MediaPayload(
                    size = bytes.size.toLong(),
                    mimeType = mimeType,
                    inlineBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                    inlineSha256Base64 = sha256Base64(bytes)
                )
            } else {
                MediaPayload(
                    size = resolvedSize,
                    mimeType = mimeType,
                    binary = BinaryPayload(
                        uri = parsed,
                        token = message.id,
                        size = resolvedSize,
                        mimeType = mimeType,
                        sha256Base64 = sha256Base64(parsed)
                    )
                )
            }
        }.getOrElse { error ->
            Log.w(TAG, "Could not serialize media payload", error)
            null
        }
    }

    private fun deriveUserIdFromBluetoothAddress(address: String): String {
        val cleanAddress = address.filter { it.isLetterOrDigit() }.uppercase()
        return "BLU-${cleanAddress.takeLast(5).padStart(5, '0')}"
    }

    private fun resolveMediaSize(uri: Uri, declaredSize: Long): Long? {
        if (declaredSize > 0L) return declaredSize
        runCatching {
            appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
                if (descriptor.length > 0L) return descriptor.length
            }
        }
        runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && cursor.moveToFirst()) {
                    val size = cursor.getLong(index)
                    if (size > 0L) return size
                }
            }
        }
        return null
    }

    private fun sha256Base64(uri: Uri): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(STREAM_BUFFER_BYTES)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            } ?: return@runCatching null
            Base64.encodeToString(digest.digest(), Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun sha256Base64(bytes: ByteArray): String {
        return Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(bytes), Base64.NO_WRAP)
    }

    private data class WireBuildResult(
        val message: BlufiWireMessage,
        val binaryPayload: BinaryPayload?
    )

    private data class MediaPayload(
        val size: Long,
        val mimeType: String?,
        val inlineBase64: String? = null,
        val inlineSha256Base64: String? = null,
        val binary: BinaryPayload? = null
    )

    private data class BinaryPayload(
        val uri: Uri,
        val token: String,
        val size: Long,
        val mimeType: String?,
        val sha256Base64: String?
    )

    private companion object {
        private const val TAG = "P2pSyncEngine"
        private const val MAX_INLINE_MEDIA_BYTES = 64 * 1024L
        private const val MAX_BINARY_MEDIA_BYTES = 64L * 1024L * 1024L
        private const val STREAM_BUFFER_BYTES = 8 * 1024
    }
}
