package com.example.blufi.transport

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class BlufiLocalEndpoint(
    val host: String,
    val port: Int
)

data class BlufiRemotePeer(
    val userId: String,
    val name: String,
    val host: String,
    val port: Int,
    val transportLabel: String = "Wi-Fi Direct",
    val signalLabel: String = "Ready",
    val lastSeenAt: Long = System.currentTimeMillis(),
    val publicKey: String? = null,
    val stateVector: Map<String, Long> = emptyMap(),
    val remoteSeenLocalTimestamp: Long = 0L
)

data class BlufiWireMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val recipientId: String? = null,
    val senderPort: Int,
    val threadId: String? = null,
    val threadName: String? = null,
    val isGroupMessage: Boolean = false,
    val text: String,
    val timestamp: Long,
    val messageType: String = "text",
    val mediaName: String? = null,
    val mediaSize: Long = 0,
    val mediaMime: String? = null,
    val mediaBytesBase64: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val pollOptions: List<String> = emptyList(),
    val hasBinaryPayload: Boolean = false,
    val binaryToken: String? = null,
    val binarySize: Long = 0,
    val mediaSha256: String? = null,
    val senderPublicKey: String? = null,
    val payloadHash: String? = null,
    val signature: String? = null,
    val hopCount: Int = 0
) {
    fun toJson(): String {
        return canonicalJsonObject()
            .put("packet", "message")
            .put("senderPublicKey", senderPublicKey)
            .put("payloadHash", payloadHash)
            .put("signature", signature)
            .put("hopCount", hopCount)
            .toString()
    }

    fun canonicalPayload(): String = canonicalJsonObject().toString()

    private fun canonicalJsonObject(): JSONObject {
        return JSONObject()
            .put("id", id)
            .put("senderId", senderId)
            .put("senderName", senderName)
            .put("recipientId", recipientId)
            .put("senderPort", senderPort)
            .put("threadId", threadId)
            .put("threadName", threadName)
            .put("isGroupMessage", isGroupMessage)
            .put("text", text)
            .put("timestamp", timestamp)
            .put("messageType", messageType)
            .put("mediaName", mediaName)
            .put("mediaSize", mediaSize)
            .put("mediaMime", mediaMime)
            .put("mediaBytesBase64", mediaBytesBase64)
            .put("latitude", latitude)
            .put("longitude", longitude)
            .put("locationLabel", locationLabel)
            .put("pollOptions", JSONArray(pollOptions))
            .put("hasBinaryPayload", hasBinaryPayload)
            .put("binaryToken", binaryToken)
            .put("binarySize", binarySize)
            .put("mediaSha256", mediaSha256)
    }

    companion object {
        fun fromJson(raw: String): BlufiWireMessage? {
            return runCatching {
                val json = JSONObject(raw)
                if (json.optString("packet") != "message") return@runCatching null
                val options = json.optJSONArray("pollOptions")
                BlufiWireMessage(
                    id = json.optString("id"),
                    senderId = json.optString("senderId"),
                    senderName = json.optString("senderName"),
                    recipientId = json.optStringOrNull("recipientId"),
                    senderPort = json.optInt("senderPort", BlufiLocalTransport.TCP_PORT),
                    threadId = json.optStringOrNull("threadId"),
                    threadName = json.optStringOrNull("threadName"),
                    isGroupMessage = json.optBoolean("isGroupMessage", false),
                    text = json.optString("text"),
                    timestamp = json.optLong("timestamp", System.currentTimeMillis()),
                    messageType = json.optString("messageType", "text"),
                    mediaName = json.optStringOrNull("mediaName"),
                    mediaSize = json.optLong("mediaSize", 0L),
                    mediaMime = json.optStringOrNull("mediaMime"),
                    mediaBytesBase64 = json.optStringOrNull("mediaBytesBase64"),
                    latitude = json.optDoubleOrNull("latitude"),
                    longitude = json.optDoubleOrNull("longitude"),
                    locationLabel = json.optStringOrNull("locationLabel"),
                    pollOptions = (0 until (options?.length() ?: 0)).mapNotNull { index ->
                        options?.optString(index)?.takeIf { it.isNotBlank() }
                    },
                    hasBinaryPayload = json.optBoolean("hasBinaryPayload", false),
                    binaryToken = json.optStringOrNull("binaryToken"),
                    binarySize = json.optLong("binarySize", 0L),
                    mediaSha256 = json.optStringOrNull("mediaSha256"),
                    senderPublicKey = json.optStringOrNull("senderPublicKey"),
                    payloadHash = json.optStringOrNull("payloadHash"),
                    signature = json.optStringOrNull("signature"),
                    hopCount = json.optInt("hopCount", 0)
                ).takeIf { it.id.isNotBlank() && it.senderId.isNotBlank() }
            }.getOrNull()
        }
    }
}

class BlufiLocalTransport(private val context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val peerMap = ConcurrentHashMap<String, BlufiRemotePeer>()
    private val connectionPool = ConcurrentHashMap<String, PooledConnection>()
    private val crypto = BlufiIdentityCrypto(appContext)
    @Suppress("DEPRECATION")
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()

    private val _peers = MutableStateFlow<List<BlufiRemotePeer>>(emptyList())
    val peers: StateFlow<List<BlufiRemotePeer>> = _peers.asStateFlow()

    private val _endpoint = MutableStateFlow(currentEndpoint())
    val endpoint: StateFlow<BlufiLocalEndpoint?> = _endpoint.asStateFlow()

    private var tcpJob: Job? = null
    private var udpReceiveJob: Job? = null
    private var udpBeaconJob: Job? = null
    private var bluetoothJob: Job? = null
    private var binaryJob: Job? = null
    private var heartbeatJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private var binaryServerSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var bluetoothServerSocket: BluetoothServerSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile
    private var tcpServerBound: Boolean = false

    @Volatile
    private var localUserId: String = ""

    @Volatile
    private var localName: String = ""
    @Volatile
    private var isGroupOwner: Boolean = false
    private val replayCache = ConcurrentHashMap<String, Long>()
    private val expectedBinaryAssets = ConcurrentHashMap<String, BinaryExpectation>()
    private var stateVectorProvider: () -> Map<String, Long> = { emptyMap() }

    val identityPublicKey: String
        get() = crypto.publicKeyBase64

    fun start(
        userId: String,
        name: String,
        onMessage: (BlufiWireMessage, String) -> Unit,
        onPeerEndpoint: (BlufiRemotePeer) -> Unit = {},
        onBinaryAsset: (token: String, mediaUrl: String, mediaSize: Long) -> Unit = { _, _, _ -> },
        onBinaryProgress: (token: String, bytesReceived: Long, totalBytes: Long) -> Unit = { _, _, _ -> },
        stateVectorProvider: () -> Map<String, Long> = { emptyMap() }
    ) {
        localUserId = userId
        localName = name
        this.stateVectorProvider = stateVectorProvider
        _endpoint.value = currentEndpoint()
        acquireMulticastLock()

        if (tcpJob?.isActive != true) startTcpServer(onMessage, onPeerEndpoint)
        if (binaryJob?.isActive != true) startBinaryServer(onBinaryAsset, onBinaryProgress)
        if (udpReceiveJob?.isActive != true) startUdpReceiver()
        if (udpBeaconJob?.isActive != true) startBeaconLoop()
        if (bluetoothJob?.isActive != true) startBluetoothServer(onMessage)
        if (heartbeatJob?.isActive != true) startHeartbeatLoop()
    }

    fun broadcastNow() {
        scope.launch {
            sendBeacon()
        }
    }

    suspend fun sendMessage(host: String, port: Int, message: BlufiWireMessage): Boolean {
        return sendWireMessage(host, message, port)
    }

    suspend fun sendWireMessage(targetHost: String, message: BlufiWireMessage, port: Int = TCP_PORT): Boolean {
        return withContext(Dispatchers.IO) {
            val signedMessage = signMessageIfNeeded(message) ?: run {
                Log.e(TAG, "sendWireMessage: aborting delivery to $targetHost:$port; signing failed for message id=${message.id}")
                return@withContext false
            }
            val key = poolKey(targetHost, port)
            runCatching {
                val connection = getOrCreateConnection(targetHost, port)
                connection.mutex.withLock {
                    connection.writer.write(signedMessage.toJson())
                    connection.writer.write("\n")
                    connection.writer.flush()
                    connection.lastUsedAt = System.currentTimeMillis()
                }
                true
            }.getOrElse { error ->
                Log.e(TAG, "sendWireMessage: TCP delivery failed to $targetHost:$port for message id=${message.id}; evicting pooled socket", error)
                connectionPool[key]?.recordWriteFailure()
                closePooledConnection(key)
                false
            }
        }
    }

    suspend fun announceToGroupOwner(groupOwnerHost: String, userId: String, name: String): Boolean {
        localUserId = userId
        localName = name
        val endpoint = currentEndpoint()
        if (endpoint == null) {
            Log.w(TAG, "announceToGroupOwner: aborting; local endpoint is null and DHCP is likely still pending")
            return false
        }
        Log.d(TAG, "announceToGroupOwner: target=$groupOwnerHost local=${endpoint.host}:${endpoint.port}")
        val hello = buildSignedHelloJson(
            userId = userId,
            name = name,
            host = endpoint.host,
            port = endpoint.port,
            hosts = currentEndpoints().map { it.host },
            stateVector = stateVectorProvider()
        ) ?: run {
            Log.e(TAG, "announceToGroupOwner: signed hello construction failed for userId=$userId")
            return false
        }
        val sent = sendRawJson(groupOwnerHost, TCP_PORT, hello.toString())
        Log.d(TAG, "announceToGroupOwner: sendRawJson to $groupOwnerHost result=$sent localIp=${endpoint.host}")
        return sent
    }

    fun setWifiDirectTopology(groupOwner: Boolean) {
        isGroupOwner = groupOwner
    }

    suspend fun sendBinaryAsset(
        targetHost: String,
        token: String,
        input: InputStream,
        size: Long,
        sha256Base64: String?,
        onProgress: (bytesSent: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Boolean {
        return withContext(Dispatchers.IO) {
            var socket: Socket? = null
            runCatching {
                if (size <= 0L || size > MAX_BINARY_BYTES) return@runCatching false
                socket = Socket().apply {
                    tcpNoDelay = true
                    soTimeout = BINARY_SOCKET_TIMEOUT_MS
                    connect(InetSocketAddress(targetHost, BINARY_PORT), SOCKET_CONNECT_TIMEOUT_MS)
                }
                val activeSocket = socket ?: return@runCatching false
                val output = activeSocket.getOutputStream()
                val header = JSONObject()
                    .put("packet", "binary")
                    .put("token", token)
                    .put("size", size)
                    .put("sha256", sha256Base64)
                    .toString()
                output.write((header + "\n").toByteArray(Charsets.UTF_8))
                output.flush()
                val readyRaw = readBoundedUtf8Line(activeSocket.getInputStream(), MAX_CONTROL_LINE_BYTES) ?: return@runCatching false
                val ready = JSONObject(readyRaw)
                if (ready.optString("type").ifBlank { ready.optString("packet") } != "READY_TO_RECEIVE") {
                    return@runCatching false
                }
                val offset = ready.optLong("offset", 0L).coerceIn(0L, size)
                input.use { source ->
                    if (offset >= size) {
                        onProgress(size, size)
                        return@use true
                    }
                    skipFully(source, offset)
                    val buffer = ByteArray(BINARY_BUFFER_BYTES)
                    var sent = offset
                    onProgress(sent, size)
                    while (sent < size) {
                        val read = source.read(buffer, 0, minOf(buffer.size.toLong(), size - sent).toInt())
                        if (read <= 0) throw IOException("Binary stream ended before expected size")
                        output.write(buffer, 0, read)
                        sent += read
                        onProgress(sent, size)
                    }
                    output.flush()
                    sent == size
                }
            }.getOrElse { error ->
                logTransportError("Binary send failed to $targetHost", error)
                false
            }.also {
                runCatching { socket?.close() }
            }
        }
    }

    private fun buildSignedHelloJson(
        userId: String,
        name: String,
        host: String,
        port: Int,
        hosts: List<String>,
        stateVector: Map<String, Long>
    ): JSONObject? = runCatching {
        val canonical = JSONObject()
            .put("packet", "hello")
            .put("userId", userId)
            .put("name", name)
            .put("host", host)
            .put("port", port)
            .put("hosts", JSONArray(hosts))
            .put("stateVector", stateVectorJson(stateVector))
            .toString()
        val signature = crypto.sign(canonical) ?: run {
            Log.e(TAG, "buildSignedHelloJson: crypto.sign returned null for userId=$userId")
            return@runCatching null
        }
        JSONObject(canonical)
            .put("senderPublicKey", crypto.publicKeyBase64)
            .put("payloadHash", crypto.sha256Base64(canonical))
            .put("signature", signature)
    }.getOrElse { error ->
        Log.e(TAG, "buildSignedHelloJson: failed for userId=$userId", error)
        null
    }

    suspend fun sendBluetoothMessage(address: String, message: BlufiWireMessage): Boolean {
        return withContext(Dispatchers.IO) {
            if (!hasBluetoothConnectPermission()) return@withContext false
            val adapter = bluetoothAdapter ?: return@withContext false
            val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return@withContext false
            runCatching {
                runCatching { adapter.cancelDiscovery() }
                val socket = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.GINGERBREAD_MR1) {
                    device.createInsecureRfcommSocketToServiceRecord(BLUFI_BLUETOOTH_UUID)
                } else {
                    @Suppress("DEPRECATION")
                    device.createRfcommSocketToServiceRecord(BLUFI_BLUETOOTH_UUID)
                }
                writeBluetoothMessage(socket, message)
            }.getOrDefault(false)
        }
    }

    suspend fun sendBluetoothToBondedDevices(message: BlufiWireMessage): Boolean {
        return withContext(Dispatchers.IO) {
            if (!hasBluetoothConnectPermission()) return@withContext false
            val devices = runCatching { bluetoothAdapter?.bondedDevices.orEmpty() }.getOrDefault(emptySet())
            var delivered = false
            devices.forEach { device ->
                val address = runCatching { device.address }.getOrNull().orEmpty()
                if (address.isNotBlank() && sendBluetoothMessage(address, message)) {
                    delivered = true
                }
            }
            delivered
        }
    }

    fun currentEndpoint(): BlufiLocalEndpoint? {
        val host = localIpv4Addresses().firstOrNull()
        return host?.let { BlufiLocalEndpoint(it, TCP_PORT) }
    }

    fun currentEndpoints(): List<BlufiLocalEndpoint> {
        return localIpv4Addresses().map { BlufiLocalEndpoint(it, TCP_PORT) }
    }

    fun stop() {
        scope.launch {
            runCatching { serverSocket?.close() }
            runCatching { binaryServerSocket?.close() }
            runCatching { udpSocket?.close() }
            runCatching { bluetoothServerSocket?.close() }
            connectionPool.values.forEach { it.close() }
            connectionPool.clear()
            replayCache.clear()
            expectedBinaryAssets.clear()
            listOf(tcpJob, binaryJob, udpReceiveJob, udpBeaconJob, bluetoothJob, heartbeatJob).forEach { job ->
                runCatching { job?.cancelAndJoin() }
            }
            tcpJob = null
            binaryJob = null
            udpReceiveJob = null
            udpBeaconJob = null
            bluetoothJob = null
            heartbeatJob = null
            tcpServerBound = false
            serverSocket = null
            binaryServerSocket = null
            udpSocket = null
            bluetoothServerSocket = null
            releaseMulticastLock()
        }
    }

    private fun startTcpServer(
        onMessage: (BlufiWireMessage, String) -> Unit,
        onPeerEndpoint: (BlufiRemotePeer) -> Unit
    ) {
        tcpJob = scope.launch {
            tcpServerBound = false
            runCatching {
                serverSocket = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(TCP_PORT))
                }
                tcpServerBound = true
                Log.d(TAG, "startTcpServer: bound TCP server on port $TCP_PORT")
                while (isActive) {
                    val socket = runCatching { serverSocket?.accept() }.getOrElse { error ->
                        if (isActive) Log.w(TAG, "startTcpServer: accept failed while server is active", error)
                        null
                    } ?: continue
                    launch {
                        handleIncomingSocket(socket, onMessage, onPeerEndpoint)
                    }
                }
            }.onFailure { error ->
                tcpServerBound = false
                Log.e(TAG, "startTcpServer: TCP server stopped before/after bind", error)
            }
        }
    }

    private fun startBinaryServer(
        onBinaryAsset: (token: String, mediaUrl: String, mediaSize: Long) -> Unit,
        onBinaryProgress: (token: String, bytesReceived: Long, totalBytes: Long) -> Unit
    ) {
        binaryJob = scope.launch {
            runCatching {
                binaryServerSocket = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(BINARY_PORT))
                }
                while (isActive) {
                    val socket = runCatching { binaryServerSocket?.accept() }.getOrNull() ?: continue
                    launch { handleIncomingBinarySocket(socket, onBinaryAsset, onBinaryProgress) }
                }
            }.onFailure { error ->
                logTransportError("Binary server stopped", error)
            }
        }
    }

    private suspend fun handleIncomingSocket(
        socket: Socket,
        onMessage: (BlufiWireMessage, String) -> Unit,
        onPeerEndpoint: (BlufiRemotePeer) -> Unit
    ) {
        withContext(Dispatchers.IO) {
            runCatching {
                socket.use { activeSocket ->
                    val remoteHost = activeSocket.inetAddress?.hostAddress.orEmpty()
                    val input = activeSocket.getInputStream()
                    val writer = BufferedWriter(OutputStreamWriter(activeSocket.getOutputStream(), Charsets.UTF_8))
                    while (isActive) {
                        val raw = readBoundedUtf8Line(input) ?: break
                        processIncomingJsonLine(raw, remoteHost, onMessage, onPeerEndpoint, writer)
                    }
                }
            }.onFailure { error ->
                logTransportError("TCP receive failed", error)
            }
        }
    }

    private suspend fun handleIncomingBinarySocket(
        socket: Socket,
        onBinaryAsset: (token: String, mediaUrl: String, mediaSize: Long) -> Unit,
        onBinaryProgress: (token: String, bytesReceived: Long, totalBytes: Long) -> Unit
    ) {
        withContext(Dispatchers.IO) {
            runCatching {
                socket.use { activeSocket ->
                    activeSocket.soTimeout = BINARY_SOCKET_TIMEOUT_MS
                    val input = activeSocket.getInputStream()
                    val headerRaw = readBoundedUtf8Line(input, MAX_CONTROL_LINE_BYTES) ?: return@use
                    val header = JSONObject(headerRaw)
                    if (header.optString("packet") != "binary") return@use
                    val token = header.optString("token")
                    val size = header.optLong("size", -1)
                    val expectedSha = header.optStringOrNull("sha256")
                    if (!isSafeToken(token) || size !in 1..MAX_BINARY_BYTES) return@use
                    val expected = expectedBinaryAssets[token] ?: return@use
                    if (expected.size != size || expected.sha256Base64 != expectedSha) return@use
                    val offset = prepareBinaryResumeOffset(token, size, expectedSha)
                    val output = activeSocket.getOutputStream()
                    output.write(
                        (JSONObject()
                            .put("packet", "READY_TO_RECEIVE")
                            .put("type", "READY_TO_RECEIVE")
                            .put("token", token)
                            .put("offset", offset)
                            .toString() + "\n").toByteArray(Charsets.UTF_8)
                    )
                    output.flush()
                    val file = receiveBinaryToFile(input, token, size, offset, onBinaryProgress)
                    if (!expectedSha.isNullOrBlank() && file.sha256Base64 != expectedSha) {
                        runCatching { File(file.path).delete() }
                        runCatching { binaryPartialFile(token).delete() }
                        return@use
                    }
                    expectedBinaryAssets.remove(token)
                    onBinaryAsset(token, Uri.fromFile(File(file.path)).toString(), size)
                }
            }.onFailure { error ->
                logTransportError("Binary receive failed", error)
            }
        }
    }

    private fun startUdpReceiver() {
        udpReceiveJob = scope.launch {
            runCatching {
                udpSocket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(UDP_PORT))
                }
                val buffer = ByteArray(4096)
                while (isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    runCatching { udpSocket?.receive(packet) }.onSuccess {
                        val raw = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        handleBeacon(raw, packet.address?.hostAddress.orEmpty())
                    }
                }
            }.onFailure { error ->
                logTransportError("UDP receiver stopped", error)
            }
        }
    }

    private fun startBluetoothServer(onMessage: (BlufiWireMessage, String) -> Unit) {
        bluetoothJob = scope.launch {
            if (!hasBluetoothConnectPermission()) return@launch
            val adapter = bluetoothAdapter ?: return@launch
            runCatching {
                bluetoothServerSocket = adapter.listenUsingInsecureRfcommWithServiceRecord(
                    BLUFI_BLUETOOTH_SERVICE_NAME,
                    BLUFI_BLUETOOTH_UUID
                )
                while (isActive) {
                    val socket = runCatching { bluetoothServerSocket?.accept() }.getOrNull() ?: continue
                    launch {
                        handleIncomingBluetoothSocket(socket, onMessage)
                    }
                }
            }
        }
    }

    private suspend fun handleIncomingBluetoothSocket(
        socket: BluetoothSocket,
        onMessage: (BlufiWireMessage, String) -> Unit
    ) {
        withContext(Dispatchers.IO) {
            socket.use { activeSocket ->
                val remoteAddress = if (hasBluetoothConnectPermission()) {
                    runCatching { activeSocket.remoteDevice?.address }.getOrNull().orEmpty()
                } else {
                    ""
                }
                val raw = BufferedReader(InputStreamReader(activeSocket.inputStream, Charsets.UTF_8)).readLine()
                val wire = raw?.let(BlufiWireMessage::fromJson)
                if (wire != null && wire.senderId != localUserId && validateWireMessage(wire)) {
                    onMessage(wire, "bt:$remoteAddress")
                }
            }
        }
    }

    private fun startBeaconLoop() {
        udpBeaconJob = scope.launch {
            while (isActive) {
                _endpoint.value = currentEndpoint()
                sendBeacon()
                pruneOldPeers()
                delay(2_500)
            }
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                val keys = connectionPool.keys().toList()
                keys.forEach { key ->
                    val connection = connectionPool[key] ?: return@forEach
                    if (!connection.isUsable() || !sendHeartbeat(key, connection)) {
                        closePooledConnection(key)
                    }
                }
            }
        }
    }

    private suspend fun sendHeartbeat(key: String, connection: PooledConnection): Boolean {
        return withContext(Dispatchers.IO) {
            runCatching {
                val nonce = UUID.randomUUID().toString()
                connection.mutex.withLock {
                    val previousTimeout = connection.socket.soTimeout
                    try {
                        connection.socket.soTimeout = HEARTBEAT_ACK_TIMEOUT_MS
                        connection.writer.write(
                            JSONObject()
                                .put("packet", "ping")
                                .put("nonce", nonce)
                                .put("timestamp", System.currentTimeMillis())
                                .toString()
                        )
                        connection.writer.write("\n")
                        connection.writer.flush()
                        val raw = readBoundedUtf8Line(connection.input, MAX_CONTROL_LINE_BYTES)
                        val pong = raw?.let { JSONObject(it) }
                        val healthy = pong?.optString("packet") == "pong" && pong.optString("nonce") == nonce
                        if (healthy) connection.lastUsedAt = System.currentTimeMillis()
                        healthy
                    } finally {
                        runCatching { connection.socket.soTimeout = previousTimeout }
                    }
                }
            }.getOrElse { error ->
                logTransportError("Heartbeat failed for $key", error)
                false
            }
        }
    }

    private fun handleBeacon(raw: String, fallbackHost: String) {
        runCatching {
            val json = JSONObject(raw)
            if (json.optString("packet") != "beacon") return@runCatching
            if (!validateHello(json)) return@runCatching
            val userId = json.optString("userId")
            if (userId.isBlank() || userId == localUserId) return@runCatching
            val host = json.optString("host").ifBlank { fallbackHost }
            val stateVector = parseStateVector(json.optJSONObject("stateVector"))
            val peer = BlufiRemotePeer(
                userId = userId,
                name = json.optString("name").ifBlank { "blufi device" },
                host = host,
                port = json.optInt("port", TCP_PORT),
                signalLabel = "Live endpoint $host",
                publicKey = json.optStringOrNull("senderPublicKey"),
                stateVector = stateVector,
                remoteSeenLocalTimestamp = stateVector[localUserId] ?: 0L
            )
            peerMap[userId] = peer
            publishPeers()
        }
    }

    private suspend fun processIncomingJsonLine(
        raw: String,
        remoteHost: String,
        onMessage: (BlufiWireMessage, String) -> Unit,
        onPeerEndpoint: (BlufiRemotePeer) -> Unit,
        responseWriter: BufferedWriter? = null
    ) {
        if (raw.length > MAX_JSON_CHARS) return
        runCatching {
            val json = JSONObject(raw)
            when (json.optString("packet")) {
                "ping" -> {
                    val nonce = json.optString("nonce")
                    responseWriter?.let { writer ->
                        writer.write(JSONObject().put("packet", "pong").put("nonce", nonce).toString())
                        writer.write("\n")
                        writer.flush()
                    }
                }

                "pong" -> Unit

                "message" -> {
                    val wire = BlufiWireMessage.fromJson(raw)
                    if (wire != null && wire.senderId != localUserId && validateWireMessage(wire)) {
                        rememberBinaryExpectation(wire)
                        routeIfNeeded(wire, remoteHost)
                        if (shouldDeliverLocally(wire)) {
                            onMessage(wire, remoteHost)
                        }
                    }
                }

                "hello" -> {
                    val userId = json.optString("userId")
                    if (userId.isBlank() || userId == localUserId) return@runCatching
                    if (!validateHello(json)) return@runCatching
                    val host = json.optString("host").ifBlank { remoteHost }
                    val stateVector = parseStateVector(json.optJSONObject("stateVector"))
                    val peer = BlufiRemotePeer(
                        userId = userId,
                        name = json.optString("name").ifBlank { "blufi device" },
                        host = host,
                        port = json.optInt("port", TCP_PORT),
                        transportLabel = "Wi-Fi Direct",
                        signalLabel = "Wi-Fi Direct handshake $host",
                        publicKey = json.optStringOrNull("senderPublicKey"),
                        stateVector = stateVector,
                        remoteSeenLocalTimestamp = stateVector[localUserId] ?: 0L
                    )
                    peerMap[userId] = peer
                    publishPeers()
                    onPeerEndpoint(peer)
                }
            }
        }.onFailure { error ->
            logTransportError("Invalid incoming packet", error)
        }
    }

    private fun rememberBinaryExpectation(message: BlufiWireMessage) {
        val token = message.binaryToken?.takeIf(::isSafeToken) ?: return
        val sha = message.mediaSha256?.takeIf { it.isNotBlank() } ?: return
        val size = message.binarySize.takeIf { it in 1..MAX_BINARY_BYTES } ?: return
        expectedBinaryAssets[token] = BinaryExpectation(size = size, sha256Base64 = sha)
    }

    private suspend fun sendRawJson(targetHost: String, port: Int, json: String): Boolean {
        return withContext(Dispatchers.IO) {
            var socket: Socket? = null
            var writer: BufferedWriter? = null
            runCatching {
                val activeSocket = Socket().apply {
                    tcpNoDelay = true
                    soTimeout = SOCKET_TIMEOUT_MS
                    connect(InetSocketAddress(targetHost, port), SOCKET_CONNECT_TIMEOUT_MS)
                }
                socket = activeSocket
                val activeWriter = BufferedWriter(OutputStreamWriter(activeSocket.getOutputStream(), Charsets.UTF_8))
                writer = activeWriter
                activeWriter.write(json)
                activeWriter.write("\n")
                activeWriter.flush()
                true
            }.getOrElse { error ->
                logTransportError("Raw TCP send failed to $targetHost:$port", error)
                false
            }.also {
                runCatching { writer?.close() }
                runCatching { socket?.close() }
            }
        }
    }

    private fun sendBeacon() {
        if (!tcpServerBound) {
            Log.w(TAG, "sendBeacon: skipped because TCP server is not bound on port $TCP_PORT yet")
            return
        }
        val endpoints = currentEndpoints()
        val endpoint = endpoints.firstOrNull() ?: run {
            Log.w(TAG, "sendBeacon: skipped because no local IPv4 endpoint is available yet")
            return
        }
        val userId = localUserId.takeIf { it.isNotBlank() } ?: return
        val name = localName.takeIf { it.isNotBlank() } ?: "blufi device"
        val signedHello = buildSignedHelloJson(
            userId = userId,
            name = name,
            host = endpoint.host,
            port = endpoint.port,
            hosts = endpoints.map { it.host },
            stateVector = stateVectorProvider()
        ) ?: run {
            Log.e(TAG, "sendBeacon: skipping beacon; signed hello construction failed for userId=$userId")
            return
        }
        val payload = signedHello
            .put("packet", "beacon")
            .toString()
            .toByteArray(Charsets.UTF_8)

        broadcastAddresses().forEach { address ->
            runCatching {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    socket.send(DatagramPacket(payload, payload.size, address, UDP_PORT))
                }
            }.onFailure { error ->
                Log.w(TAG, "sendBeacon: UDP send to $address failed", error)
            }
        }
    }

    private fun pruneOldPeers() {
        val cutoff = System.currentTimeMillis() - 15_000L
        val removed = peerMap.entries.removeIf { it.value.lastSeenAt < cutoff }
        if (removed) publishPeers()
        pruneIdleConnections()
        pruneBinaryExpectations()
    }

    private fun publishPeers() {
        _peers.value = peerMap.values
            .sortedWith(compareByDescending<BlufiRemotePeer> { it.lastSeenAt }.thenBy { it.name })
    }

    private fun acquireMulticastLock() {
        if (multicastLock?.isHeld == true) return
        val hasPermission = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CHANGE_WIFI_MULTICAST_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            Log.e(TAG, "acquireMulticastLock: missing CHANGE_WIFI_MULTICAST_STATE; inbound UDP beacons may be dropped by Wi-Fi driver")
            return
        }
        val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
        multicastLock = wifiManager.createMulticastLock("blufi-local-transport").apply {
            setReferenceCounted(false)
            runCatching { acquire() }
                .onSuccess { Log.d(TAG, "acquireMulticastLock: multicast lock acquired") }
                .onFailure { error -> Log.e(TAG, "acquireMulticastLock: failed to acquire multicast lock", error) }
        }
    }

    private fun releaseMulticastLock() {
        multicastLock?.let { lock ->
            if (lock.isHeld) runCatching { lock.release() }
        }
        multicastLock = null
    }

    private fun localIpv4Addresses(): List<String> {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { networkInterface ->
                    networkInterface.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .filterNot { it.isLoopbackAddress || it.isLinkLocalAddress }
                        .map { it.hostAddress.orEmpty() }
                }
                .filter { it.isNotBlank() }
                .distinct()
                .sortedWith(
                    compareByDescending<String> { it.startsWith("192.168.49.") }
                        .thenByDescending { it == WIFI_DIRECT_GROUP_OWNER_HOST }
                        .thenByDescending { it.startsWith("192.168.") }
                        .thenByDescending { it.startsWith("10.") || it.startsWith("172.") }
                )
        }.getOrDefault(emptyList())
    }

    private fun broadcastAddresses(): List<InetAddress> {
        val addresses = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.interfaceAddresses.toList() }
                .mapNotNull { it.broadcast }
        }.getOrDefault(emptyList())
        return (addresses + InetAddress.getByName("255.255.255.255")).distinctBy { it.hostAddress }
    }

    companion object {
        private const val TAG = "BlufiLocalTransport"
        private const val SOCKET_TIMEOUT_MS = 5_000
        private const val BINARY_SOCKET_TIMEOUT_MS = 20_000
        private const val SOCKET_CONNECT_TIMEOUT_MS = 5_000
        private const val MAX_JSON_CHARS = 512 * 1024
        private const val MAX_CONTROL_LINE_BYTES = 64 * 1024
        private const val MAX_JSON_LINE_BYTES = 512 * 1024
        private const val MAX_BINARY_BYTES = 64L * 1024L * 1024L
        private const val BINARY_BUFFER_BYTES = 8 * 1024
        private const val CONNECTION_IDLE_MS = 60_000L
        private const val HEARTBEAT_INTERVAL_MS = 20_000L
        private const val HEARTBEAT_ACK_TIMEOUT_MS = 8_000
        private const val REPLAY_WINDOW_MS = 10 * 60_000L
        private const val REPLAY_CACHE_TTL_MS = 12 * 60_000L
        private const val BINARY_EXPECTATION_TTL_MS = 5 * 60_000L
        private const val MAX_STATE_VECTOR_ENTRIES = 256
        private const val MAX_HOPS = 3
        const val TCP_PORT = 47832
        const val UDP_PORT = 47833
        const val BINARY_PORT = 47834
        const val WIFI_DIRECT_GROUP_OWNER_HOST = "192.168.49.1"
        private const val BLUFI_BLUETOOTH_SERVICE_NAME = "blufi-secure-offline"
        private val BLUFI_BLUETOOTH_UUID: UUID = UUID.fromString("a7317f61-88f2-4fd6-9d67-24e4b91c4d68")
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun writeBluetoothMessage(socket: BluetoothSocket, message: BlufiWireMessage): Boolean {
        return runCatching {
            val signedMessage = signMessageIfNeeded(message) ?: run {
                Log.e(TAG, "writeBluetoothMessage: aborting; signing failed for message id=${message.id}")
                return@runCatching false
            }
            socket.use { activeSocket ->
                activeSocket.connect()
                OutputStreamWriter(activeSocket.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(signedMessage.toJson())
                    writer.write("\n")
                    writer.flush()
                }
            }
            Log.d(TAG, "writeBluetoothMessage: delivered id=${message.id} via Bluetooth")
            true
        }.getOrElse { error ->
            Log.e(TAG, "writeBluetoothMessage: Bluetooth delivery failed for message id=${message.id}", error)
            false
        }
    }

    private fun logTransportError(message: String, error: Throwable) {
        if (error is IOException || error is Exception) {
            Log.w(TAG, message, error)
        }
    }

    private fun signMessageIfNeeded(message: BlufiWireMessage): BlufiWireMessage? {
        if (!message.signature.isNullOrBlank() && !message.payloadHash.isNullOrBlank() && !message.senderPublicKey.isNullOrBlank()) {
            return message
        }
        return runCatching {
            val unsigned = message.copy(
                senderPublicKey = null,
                payloadHash = null,
                signature = null
            )
            val canonical = unsigned.canonicalPayload()
            val signature = crypto.sign(canonical) ?: run {
                Log.e(TAG, "signMessageIfNeeded: crypto.sign returned null for message id=${message.id} type=${message.messageType}")
                return@runCatching null
            }
            unsigned.copy(
                senderPublicKey = crypto.publicKeyBase64,
                payloadHash = crypto.sha256Base64(canonical),
                signature = signature
            )
        }.getOrElse { error ->
            Log.e(TAG, "signMessageIfNeeded: exception while signing message id=${message.id}", error)
            null
        }
    }

    private fun validateWireMessage(message: BlufiWireMessage): Boolean {
        if (!isSafeId(message.id) || !isSafeId(message.senderId)) {
            Log.w(TAG, "validateWireMessage: dropped packet with unsafe id=${message.id} sender=${message.senderId}")
            return false
        }
        if (message.recipientId != null && !isSafeId(message.recipientId)) {
            Log.w(TAG, "validateWireMessage: dropped message id=${message.id}; unsafe recipient=${message.recipientId}")
            return false
        }
        if (message.text.length > 16_384) {
            Log.w(TAG, "validateWireMessage: dropped message id=${message.id}; text length=${message.text.length}")
            return false
        }
        if (message.pollOptions.size > 12 || message.pollOptions.any { it.length > 240 }) {
            Log.w(TAG, "validateWireMessage: dropped message id=${message.id}; invalid poll option payload")
            return false
        }
        if (message.mediaBytesBase64 != null && message.mediaBytesBase64.length > MAX_JSON_CHARS) {
            Log.w(TAG, "validateWireMessage: dropped message id=${message.id}; inline media too large")
            return false
        }
        val canonical = message.copy(senderPublicKey = null, payloadHash = null, signature = null).canonicalPayload()
        if (message.payloadHash != crypto.sha256Base64(canonical)) {
            Log.w(TAG, "validateWireMessage: dropped message id=${message.id}; payload hash mismatch")
            return false
        }
        if (!crypto.verify(canonical, message.signature, message.senderPublicKey)) {
            Log.w(TAG, "validateWireMessage: dropped message id=${message.id}; signature verification failed")
            return false
        }
        return acceptFreshPacket(message)
    }

    private fun acceptFreshPacket(message: BlufiWireMessage): Boolean {
        val now = System.currentTimeMillis()
        val clockSkew = kotlin.math.abs(now - message.timestamp)
        if (clockSkew > REPLAY_WINDOW_MS) {
            Log.w(
                TAG,
                "acceptFreshPacket: dropped message id=${message.id} sender=${message.senderId}; clockSkew=${clockSkew}ms window=${REPLAY_WINDOW_MS}ms senderTimestamp=${message.timestamp} localNow=$now"
            )
            return false
        }
        pruneReplayCache(now)
        val replayKey = "${message.senderId}:${message.payloadHash.orEmpty()}"
        val isReplay = replayCache.putIfAbsent(replayKey, now) != null
        if (isReplay) {
            Log.w(TAG, "acceptFreshPacket: dropped duplicate/replay message id=${message.id} sender=${message.senderId}")
        }
        return !isReplay
    }

    private fun pruneReplayCache(now: Long = System.currentTimeMillis()) {
        val cutoff = now - REPLAY_CACHE_TTL_MS
        replayCache.entries.removeIf { it.value < cutoff }
    }

    private fun pruneBinaryExpectations(now: Long = System.currentTimeMillis()) {
        val cutoff = now - BINARY_EXPECTATION_TTL_MS
        expectedBinaryAssets.entries.removeIf { it.value.createdAt < cutoff }
    }

    private fun validateHello(json: JSONObject): Boolean {
        val canonical = JSONObject()
            .put("packet", "hello")
            .put("userId", json.optString("userId"))
            .put("name", json.optString("name"))
            .put("host", json.optString("host"))
            .put("port", json.optInt("port", TCP_PORT))
            .put("hosts", json.optJSONArray("hosts") ?: JSONArray())
            .put("stateVector", json.optJSONObject("stateVector") ?: JSONObject())
            .toString()
        if (json.optString("payloadHash") != crypto.sha256Base64(canonical)) {
            Log.w(TAG, "validateHello: dropped hello/beacon for userId=${json.optString("userId")}; payload hash mismatch")
            return false
        }
        val verified = crypto.verify(canonical, json.optStringOrNull("signature"), json.optStringOrNull("senderPublicKey"))
        if (!verified) {
            Log.w(TAG, "validateHello: dropped hello/beacon for userId=${json.optString("userId")}; signature verification failed")
        }
        return verified
    }

    private fun stateVectorJson(stateVector: Map<String, Long>): JSONObject {
        val json = JSONObject()
        stateVector.entries
            .filter { isSafeId(it.key) && it.value > 0L }
            .sortedBy { it.key }
            .take(MAX_STATE_VECTOR_ENTRIES)
            .forEach { (userId, timestamp) -> json.put(userId, timestamp) }
        return json
    }

    private fun parseStateVector(json: JSONObject?): Map<String, Long> {
        if (json == null) return emptyMap()
        return runCatching {
            json.keys().asSequence()
                .filter { isSafeId(it) }
                .take(MAX_STATE_VECTOR_ENTRIES)
                .associateWith { key -> json.optLong(key, 0L).coerceAtLeast(0L) }
                .filterValues { it > 0L }
        }.getOrDefault(emptyMap())
    }

    private suspend fun routeIfNeeded(message: BlufiWireMessage, remoteHost: String) {
        if (!isGroupOwner || message.hopCount >= MAX_HOPS) return
        val targets = if (message.isGroupMessage) {
            peerMap.values.filter { it.userId != message.senderId && it.host != remoteHost }
        } else {
            message.recipientId?.let { recipient -> peerMap[recipient]?.let(::listOf) }.orEmpty()
        }
        targets.forEach { peer ->
            sendWireMessage(peer.host, message.copy(hopCount = message.hopCount + 1), peer.port)
        }
    }

    private fun shouldDeliverLocally(message: BlufiWireMessage): Boolean {
        return message.recipientId.isNullOrBlank() || message.recipientId == localUserId || message.isGroupMessage
    }

    private fun getOrCreateConnection(host: String, port: Int): PooledConnection {
        val key = poolKey(host, port)
        val existing = connectionPool[key]
        if (existing != null && existing.isUsable()) return existing
        closePooledConnection(key)
        val socket = Socket().apply {
            tcpNoDelay = true
            keepAlive = true
            soTimeout = SOCKET_TIMEOUT_MS
            connect(InetSocketAddress(host, port), SOCKET_CONNECT_TIMEOUT_MS)
        }
        return PooledConnection(
            socket = socket,
            input = socket.getInputStream(),
            writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
        ).also { connectionPool[key] = it }
    }

    private fun closePooledConnection(key: String) {
        connectionPool.remove(key)?.close()
    }

    private fun pruneIdleConnections() {
        val cutoff = System.currentTimeMillis() - CONNECTION_IDLE_MS
        connectionPool.entries.removeIf { entry ->
            val stale = entry.value.lastUsedAt < cutoff || !entry.value.isUsable()
            if (stale) entry.value.close()
            stale
        }
    }

    private fun poolKey(host: String, port: Int): String = "$host:$port"

    private fun readBoundedUtf8Line(input: InputStream, maxBytes: Int = MAX_JSON_LINE_BYTES): String? {
        val buffer = ByteArrayOutputStream()
        while (buffer.size() <= maxBytes) {
            val next = input.read()
            if (next == -1) return if (buffer.size() == 0) null else buffer.toString(Charsets.UTF_8.name())
            if (next == '\n'.code) return buffer.toString(Charsets.UTF_8.name())
            if (next != '\r'.code) buffer.write(next)
        }
        throw IOException("Incoming JSON line exceeded $maxBytes bytes")
    }

    private fun receiveBinaryToFile(
        input: InputStream,
        token: String,
        size: Long,
        offset: Long,
        onBinaryProgress: (token: String, bytesReceived: Long, totalBytes: Long) -> Unit
    ): ReceivedBinaryFile {
        val partialFile = binaryPartialFile(token)
        val completeFile = binaryCompleteFile(token)
        val digest = MessageDigest.getInstance("SHA-256")
        val safeOffset = offset.coerceIn(0L, size)
        if (safeOffset == size && completeFile.exists()) {
            return ReceivedBinaryFile(
                path = completeFile.absolutePath,
                sha256Base64 = sha256File(completeFile)
            )
        }
        if (safeOffset > 0L) {
            seedDigestFromFile(partialFile, digest, safeOffset)
        }
        var remaining = size - safeOffset
        var received = safeOffset
        val buffer = ByteArray(BINARY_BUFFER_BYTES)
        FileOutputStream(partialFile, safeOffset > 0L).use { output ->
            while (remaining > 0) {
                val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (read <= 0) throw IOException("Binary stream ended early")
                output.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                remaining -= read
                received += read
                onBinaryProgress(token, received, size)
            }
            output.flush()
        }
        if (completeFile.exists()) runCatching { completeFile.delete() }
        if (!partialFile.renameTo(completeFile)) {
            partialFile.copyTo(completeFile, overwrite = true)
            partialFile.delete()
        }
        return ReceivedBinaryFile(
            path = completeFile.absolutePath,
            sha256Base64 = android.util.Base64.encodeToString(digest.digest(), android.util.Base64.NO_WRAP)
        )
    }

    private fun prepareBinaryResumeOffset(token: String, size: Long, expectedSha: String?): Long {
        val completeFile = binaryCompleteFile(token)
        if (completeFile.exists()) {
            if (completeFile.length() == size && (expectedSha.isNullOrBlank() || sha256File(completeFile) == expectedSha)) {
                return size
            }
            runCatching { completeFile.delete() }
        }
        val partialFile = binaryPartialFile(token)
        if (!partialFile.exists()) return 0L
        val length = partialFile.length()
        return if (length in 1 until size) {
            length
        } else {
            runCatching { partialFile.delete() }
            0L
        }
    }

    private fun seedDigestFromFile(file: File, digest: MessageDigest, bytes: Long) {
        if (!file.exists() || bytes <= 0L) return
        var remaining = bytes
        val buffer = ByteArray(BINARY_BUFFER_BYTES)
        FileInputStream(file).use { input ->
            while (remaining > 0L) {
                val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (read <= 0) throw IOException("Partial binary stream ended early")
                digest.update(buffer, 0, read)
                remaining -= read
            }
        }
    }

    private fun sha256File(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BINARY_BUFFER_BYTES)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return android.util.Base64.encodeToString(digest.digest(), android.util.Base64.NO_WRAP)
    }

    private fun binaryPartialFile(token: String): File {
        val directory = File(appContext.filesDir, "received_binary").apply { mkdirs() }
        return File(directory, "${safeBinaryName(token)}.part")
    }

    private fun binaryCompleteFile(token: String): File {
        val directory = File(appContext.filesDir, "received_binary").apply { mkdirs() }
        return File(directory, "${safeBinaryName(token)}.bin")
    }

    private fun safeBinaryName(token: String): String = token.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun skipFully(input: InputStream, bytes: Long) {
        var remaining = bytes
        val buffer = ByteArray(BINARY_BUFFER_BYTES)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (read <= 0) throw IOException("Could not skip to resume offset")
                remaining -= read
            }
        }
    }

    private fun drainBounded(input: InputStream, size: Long) {
        var remaining = size
        val buffer = ByteArray(BINARY_BUFFER_BYTES)
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read <= 0) throw IOException("Binary stream ended early")
            remaining -= read
        }
    }

    private fun isSafeId(value: String): Boolean = value.length in 3..96 && value.all {
        it.isLetterOrDigit() || it == '-' || it == '_' || it == ':'
    }

    private fun isSafeToken(value: String): Boolean = value.length in 8..128 && value.all {
        it.isLetterOrDigit() || it == '-' || it == '_' || it == '.'
    }

    private data class PooledConnection(
        val socket: Socket,
        val input: InputStream,
        val writer: BufferedWriter,
        val mutex: Mutex = Mutex(),
        @Volatile var lastUsedAt: Long = System.currentTimeMillis(),
        @Volatile var consecutiveWriteFailures: Int = 0
    ) {
        fun isUsable(): Boolean =
            socket.isConnected &&
                !socket.isClosed &&
                !socket.isInputShutdown &&
                !socket.isOutputShutdown &&
                consecutiveWriteFailures == 0

        fun recordWriteFailure() {
            consecutiveWriteFailures++
        }

        fun close() {
            runCatching { writer.close() }
            runCatching { socket.close() }
        }
    }

    private data class ReceivedBinaryFile(
        val path: String,
        val sha256Base64: String
    )

    private data class BinaryExpectation(
        val size: Long,
        val sha256Base64: String,
        val createdAt: Long = System.currentTimeMillis()
    )
}

private fun JSONObject.optStringOrNull(name: String): String? {
    return if (has(name) && !isNull(name)) optString(name).takeIf { it.isNotBlank() } else null
}

private fun JSONObject.optDoubleOrNull(name: String): Double? {
    return if (has(name) && !isNull(name)) optDouble(name) else null
}
