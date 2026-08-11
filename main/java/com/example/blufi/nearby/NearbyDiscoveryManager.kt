package com.example.blufi.nearby

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.NetworkInfo
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.blufi.data.datasource.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NearbyPeer(
    val stableId: String,
    val displayName: String,
    val transportLabel: String,
    val address: String,
    val signalLabel: String,
    val isNearby: Boolean = true
)

data class WifiDirectConnectionState(
    val connected: Boolean = false,
    val groupFormed: Boolean = false,
    val isGroupOwner: Boolean = false,
    val groupOwnerHost: String? = null,
    val statusLabel: String = "Idle"
)

class NearbyDiscoveryManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settingsDataStore = SettingsDataStore(appContext)
    @Suppress("DEPRECATION")
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private val wifiP2pManager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private val wifiChannel = runCatching {
        if (hasWifiDirectPermission()) {
            wifiP2pManager?.initialize(context, context.mainLooper, null)
        } else {
            null
        }
    }.getOrNull()

    private val peerMap = linkedMapOf<String, NearbyPeer>()
    private val wifiDeviceMap = linkedMapOf<String, WifiP2pDevice>()
    private val _peers = MutableStateFlow<List<NearbyPeer>>(emptyList())
    val peers: StateFlow<List<NearbyPeer>> = _peers.asStateFlow()
    private val _wifiConnectionState = MutableStateFlow(WifiDirectConnectionState())
    val wifiConnectionState: StateFlow<WifiDirectConnectionState> = _wifiConnectionState.asStateFlow()

    private var receiverRegistered = false
    private var discoveryJob: Job? = null
    private var urgentScanRequested = false
    private var foregroundBoost = true
    private var stagnantScanCycles = 0
    private var lastPublishedPeerCount = 0

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> handleBluetoothDevice(intent)
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestWifiPeers()
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> handleWifiConnectionChanged(intent)
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> handleWifiStateChanged(intent)
            }
        }
    }

    fun startDiscovery(foreground: Boolean = true) {
        foregroundBoost = foreground
        urgentScanRequested = true
        registerIfNeeded()
        if (discoveryJob?.isActive == true) return
        discoveryJob = scope.launch {
            settingsDataStore.settingsFlow.collectLatest { settings ->
                if (!settings.autoScanNearby) {
                    stopActiveDiscovery()
                    return@collectLatest
                }
                stagnantScanCycles = 0
                while (isActive) {
                    val urgent = urgentScanRequested
                    urgentScanRequested = false
                    val before = peerMap.size
                    discoverBluetooth()
                    discoverWifiDirect()
                    delay(ACTIVE_SCAN_WINDOW_MS)
                    requestWifiPeers()
                    stopActiveDiscovery()
                    val after = peerMap.size
                    val discoveredNewPeer = after > before || after > lastPublishedPeerCount
                    stagnantScanCycles = if (discoveredNewPeer || urgent) 0 else stagnantScanCycles + 1
                    lastPublishedPeerCount = after
                    delay(nextScanPauseMs(urgent))
                }
            }
        }
    }

    fun requestImmediateScan() {
        urgentScanRequested = true
        if (discoveryJob?.isActive == true) {
            discoveryJob?.cancel()
            discoveryJob = null
        }
        startDiscovery(foreground = true)
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        stopActiveDiscovery()
    }

    fun connect(peer: NearbyPeer) {
        val manager = wifiP2pManager ?: return
        val channel = wifiChannel ?: return
        if (!peer.stableId.startsWith("wifi:")) return
        if (!hasWifiDirectPermission()) return
        val device = wifiDeviceMap[peer.stableId] ?: return
        val config = WifiP2pConfig().apply {
            deviceAddress = device.deviceAddress
            wps.setup = WpsInfo.PBC
        }
        runCatching {
            manager.connect(channel, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _wifiConnectionState.value = _wifiConnectionState.value.copy(statusLabel = "Connecting to ${peer.displayName}")
                }

                override fun onFailure(reason: Int) {
                    _wifiConnectionState.value = _wifiConnectionState.value.copy(statusLabel = "Connect failed: ${wifiFailureLabel(reason)}")
                }
            })
        }.onFailure {
            Log.w(TAG, "Wi-Fi Direct connect failed", it)
        }
    }

    fun disconnect() {
        val manager = wifiP2pManager ?: return
        val channel = wifiChannel ?: return
        if (!hasWifiDirectPermission()) return
        runCatching {
            manager.removeGroup(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _wifiConnectionState.value = WifiDirectConnectionState(statusLabel = "Disconnected")
                }

                override fun onFailure(reason: Int) {
                    _wifiConnectionState.value = _wifiConnectionState.value.copy(statusLabel = "Disconnect failed: ${wifiFailureLabel(reason)}")
                }
            })
        }.onFailure {
            Log.w(TAG, "Wi-Fi Direct disconnect failed", it)
        }
    }

    fun cleanup() {
        stopDiscovery()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(receiver) }
            receiverRegistered = false
        }
        scope.cancel()
    }

    private fun stopActiveDiscovery() {
        runCatching { bluetoothAdapter?.cancelDiscovery() }
        runCatching { wifiP2pManager?.stopPeerDiscovery(wifiChannel, null) }
    }

    private fun nextScanPauseMs(urgent: Boolean): Long {
        return when {
            urgent -> FAST_RESCAN_PAUSE_MS
            foregroundBoost && stagnantScanCycles < STAGNANT_SCAN_THRESHOLD -> FOREGROUND_RESCAN_PAUSE_MS
            else -> COOLDOWN_RESCAN_PAUSE_MS
        }
    }

    private fun registerIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        receiverRegistered = true
    }

    private fun discoverBluetooth() {
        val adapter = bluetoothAdapter ?: return
        if (!hasBluetoothPermission()) return
        runCatching {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            adapter.startDiscovery()
        }
    }

    private fun discoverWifiDirect() {
        val manager = wifiP2pManager ?: return
        val channel = wifiChannel ?: return
        if (!hasWifiDirectPermission()) return
        runCatching {
            manager.discoverPeers(channel, null)
        }
    }

    private fun requestWifiPeers() {
        val manager = wifiP2pManager ?: return
        val channel = wifiChannel ?: return
        if (!hasWifiDirectPermission()) return
        runCatching {
            manager.requestPeers(channel) { peerList ->
                peerList.deviceList.forEach { device ->
                    upsertWifiPeer(device)
                }
            }
        }
    }

    private fun handleBluetoothDevice(intent: Intent) {
        val device: BluetoothDevice =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            } ?: return

        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
        upsertBluetoothPeer(device, rssi)
    }

    private fun upsertBluetoothPeer(device: BluetoothDevice, rssi: Short) {
        val address = device.address ?: return
        val name = safeBluetoothName(device)
        peerMap["bt:$address"] = NearbyPeer(
            stableId = "bt:$address",
            displayName = name,
            transportLabel = "Bluetooth",
            address = address,
            signalLabel = if (rssi == Short.MIN_VALUE) "Signal unknown" else "RSSI $rssi dBm"
        )
        publishPeers()
    }

    private fun upsertWifiPeer(device: WifiP2pDevice) {
        val address = device.deviceAddress ?: return
        val name = device.deviceName?.takeIf { it.isNotBlank() } ?: "Wi-Fi Direct device"
        wifiDeviceMap["wifi:$address"] = device
        peerMap["wifi:$address"] = NearbyPeer(
            stableId = "wifi:$address",
            displayName = name,
            transportLabel = "Wi-Fi Direct",
            address = address,
            signalLabel = statusLabel(device.status)
        )
        publishPeers()
    }

    private fun publishPeers() {
        _peers.value = peerMap.values.sortedWith(compareBy({ it.transportLabel }, { it.displayName }))
    }

    private fun handleWifiConnectionChanged(intent: Intent) {
        if (!hasWifiDirectPermission()) return
        val networkInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(WifiP2pManager.EXTRA_NETWORK_INFO, NetworkInfo::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(WifiP2pManager.EXTRA_NETWORK_INFO)
        }
        if (networkInfo?.isConnected == true) {
            requestConnectionInfo()
        } else {
            _wifiConnectionState.value = WifiDirectConnectionState(statusLabel = "Wi-Fi Direct disconnected")
        }
    }

    private fun handleWifiStateChanged(intent: Intent) {
        val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, WifiP2pManager.WIFI_P2P_STATE_DISABLED)
        if (state == WifiP2pManager.WIFI_P2P_STATE_DISABLED) {
            _wifiConnectionState.value = WifiDirectConnectionState(statusLabel = "Wi-Fi Direct disabled")
        }
    }

    private fun requestConnectionInfo() {
        val manager = wifiP2pManager ?: return
        val channel = wifiChannel ?: return
        if (!hasWifiDirectPermission()) return
        scope.launch {
            Log.d(TAG, "requestConnectionInfo: waiting ${DHCP_SETTLE_DELAY_MS}ms for DHCP assignment")
            delay(DHCP_SETTLE_DELAY_MS)
            runCatching {
                manager.requestConnectionInfo(channel) { info ->
                    val host = info.groupOwnerAddress?.hostAddress
                    Log.d(
                        TAG,
                        "requestConnectionInfo result: groupFormed=${info.groupFormed}, isGroupOwner=${info.isGroupOwner}, groupOwnerAddress=$host"
                    )
                    _wifiConnectionState.value = WifiDirectConnectionState(
                        connected = info.groupFormed,
                        groupFormed = info.groupFormed,
                        isGroupOwner = info.isGroupOwner,
                        groupOwnerHost = host,
                        statusLabel = when {
                            !info.groupFormed -> "Wi-Fi Direct idle"
                            info.isGroupOwner -> "Group Owner - ready on 192.168.49.1"
                            !host.isNullOrBlank() -> "Client - Group Owner at $host"
                            else -> "Connected"
                        }
                    )
                }
            }.onFailure { error ->
                Log.e(TAG, "requestConnectionInfo: WifiP2pManager call failed", error)
            }
        }
    }

    private fun statusLabel(status: Int): String {
        return when (status) {
            WifiP2pDevice.AVAILABLE -> "Available"
            WifiP2pDevice.INVITED -> "Invited"
            WifiP2pDevice.CONNECTED -> "Connected"
            WifiP2pDevice.FAILED -> "Failed"
            WifiP2pDevice.UNAVAILABLE -> "Unavailable"
            else -> "Nearby"
        }
    }

    private fun safeBluetoothName(device: BluetoothDevice): String {
        return if (hasBluetoothPermission()) {
            device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth device"
        } else {
            "Bluetooth device"
        }
    }

    private fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun hasWifiDirectPermission(): Boolean {
        val hasWifiState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_WIFI_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val hasNearbyPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val hasLocationPermission =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        return hasWifiState && hasNearbyPermission && hasLocationPermission
    }

    private fun wifiFailureLabel(reason: Int): String {
        return when (reason) {
            WifiP2pManager.P2P_UNSUPPORTED -> "P2P unsupported"
            WifiP2pManager.BUSY -> "Busy"
            WifiP2pManager.ERROR -> "System error"
            else -> "Reason $reason"
        }
    }

    companion object {
        private const val TAG = "NearbyDiscoveryManager"
        private const val ACTIVE_SCAN_WINDOW_MS = 10_000L
        private const val FAST_RESCAN_PAUSE_MS = 1_500L
        private const val FOREGROUND_RESCAN_PAUSE_MS = 8_000L
        private const val COOLDOWN_RESCAN_PAUSE_MS = 60_000L
        private const val DHCP_SETTLE_DELAY_MS = 2_500L
        private const val STAGNANT_SCAN_THRESHOLD = 3
    }
}
