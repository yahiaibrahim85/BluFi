package com.example.blufi

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image as ComposeImage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.blufi.data.datasource.LocalAppSettings
import com.example.blufi.nearby.NearbyDiscoveryManager
import com.example.blufi.nearby.NearbyPeer
import com.example.blufi.nearby.WifiDirectConnectionState
import com.example.blufi.qr.BlufiQrContact
import com.example.blufi.qr.buildBlufiQrPayload
import com.example.blufi.qr.generateQrBitmap
import com.example.blufi.qr.parseBlufiQrPayload
import com.example.blufi.transport.BlufiLocalEndpoint
import com.example.blufi.transport.BlufiLocalTransport
import com.example.blufi.transport.BlufiRemotePeer
import com.example.blufi.transport.BlufiWireMessage
import com.example.blufi.transport.P2pSyncEngine
import com.example.blufi.transport.P2pThreadDescriptor
import com.example.blufi.ui.theme.MeshAccent
import com.example.blufi.ui.theme.MeshAccentGradient
import com.example.blufi.ui.theme.MeshAccentSecondary
import com.example.blufi.ui.theme.MeshSecureTheme
import com.example.blufi.ui.theme.MeshSuccess
import com.example.blufi.ui.theme.MeshWarning
import com.example.blufi.ui.viewmodel.CallLog
import com.example.blufi.ui.viewmodel.Contact
import com.example.blufi.ui.viewmodel.Group
import com.example.blufi.ui.viewmodel.MainViewModel
import com.example.blufi.ui.viewmodel.Message
import com.example.blufi.ui.viewmodel.MessageStatus
import com.example.blufi.ui.viewmodel.User
import com.example.blufi.voice.RecordedVoiceNote
import com.example.blufi.voice.VoiceNoteController
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        permissionLauncher.launch(blufiPermissions())
        setContent {
            val viewModel: MainViewModel = viewModel()
            BlufiRoot(viewModel)
        }
    }

    private fun blufiPermissions(): Array<String> {
        val permissions = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.NEARBY_WIFI_DEVICES
            )
        } else {
            permissions += Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions += listOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            permissions += Manifest.permission.BLUETOOTH
            permissions += Manifest.permission.BLUETOOTH_ADMIN
        }

        return permissions.toTypedArray()
    }
}

private enum class MainTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Chats("Chats", Icons.Rounded.Forum),
    Groups("Groups", Icons.Rounded.Groups),
    Reader("Reader", Icons.Rounded.QrCodeScanner),
    Calls("Calls", Icons.Rounded.Call),
    Settings("Settings", Icons.Rounded.Settings)
}

private sealed class ThreadTarget {
    data class Direct(val contact: Contact) : ThreadTarget()
    data class GroupThread(val group: Group) : ThreadTarget()

    val id: String
        get() = when (this) {
            is Direct -> contact.id
            is GroupThread -> group.id
        }

    val title: String
        get() = when (this) {
            is Direct -> contact.displayName
            is GroupThread -> group.name
        }

    val subtitle: String
        get() = when (this) {
            is Direct -> "${contact.userId}  |  ${contact.transportLabel}"
            is GroupThread -> group.subtitle
        }

    val participantNames: List<String>
        get() = when (this) {
            is Direct -> listOf(contact.displayName)
            is GroupThread -> group.memberNames
        }

    val isGroup: Boolean
        get() = this is GroupThread
}

private data class ActiveCallState(
    val target: ThreadTarget.Direct,
    val startedAt: Long,
    val muted: Boolean = false,
    val speakerEnabled: Boolean = true
)

private sealed class RootDestination {
    data object Loading : RootDestination()
    data object Registration : RootDestination()
    data class Home(val user: User) : RootDestination()
    data class Thread(val user: User, val target: ThreadTarget) : RootDestination()
    data class Call(val user: User, val call: ActiveCallState) : RootDestination()

    val key: String
        get() = when (this) {
            Loading -> "loading"
            Registration -> "registration"
            is Home -> "home"
            is Thread -> "thread:${target.id}"
            is Call -> "call:${call.target.id}:${call.startedAt}"
        }
}

private data class PickedAsset(
    val uri: String,
    val name: String,
    val size: Long
)

private data class PendingReaderContact(
    val sourceName: String,
    val suggestedName: String,
    val userId: String,
    val transportLabel: String,
    val isNearby: Boolean,
    val profilePic: String? = null,
    val endpointHost: String? = null,
    val endpointPort: Int = 0,
    val endpointHosts: List<String> = emptyList(),
    val bluetoothAddress: String? = null,
    val publicKey: String? = null
)

private data class SharedLocation(
    val latitude: Double,
    val longitude: Double,
    val label: String
)

@Composable
private fun BlufiRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf<User?>(null) }
    var userResolved by remember { mutableStateOf(false) }
    val contacts by viewModel.allContacts.collectAsState(initial = emptyList())
    val groups by viewModel.allGroups.collectAsState(initial = emptyList())
    val calls by viewModel.allCalls.collectAsState(initial = emptyList())
    val settings by viewModel.settingsFlow.collectAsState(initial = LocalAppSettings())
    val localTransport = remember { BlufiLocalTransport(context.applicationContext) }
    val rootSyncEngine = remember(localTransport) { P2pSyncEngine(context.applicationContext, localTransport) }
    val livePeers by localTransport.peers.collectAsState(initial = emptyList())
    val localEndpoint by localTransport.endpoint.collectAsState(initial = null)
    val localEndpoints = remember(localEndpoint) { localTransport.currentEndpoints() }
    val latestContacts by rememberUpdatedState(contacts)

    var selectedTarget by remember { mutableStateOf<ThreadTarget?>(null) }
    var activeCall by remember { mutableStateOf<ActiveCallState?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.currentUser.collect {
            currentUser = it
            userResolved = true
        }
    }

    LaunchedEffect(currentUser?.userId) {
        currentUser?.let { user ->
            while (true) {
                localTransport.start(
                    userId = user.userId,
                    name = user.name,
                    onMessage = { wireMessage, remoteHost ->
                        val isForThisDevice = wireMessage.recipientId.isNullOrBlank() ||
                            wireMessage.recipientId == user.userId ||
                            wireMessage.isGroupMessage
                        if (isForThisDevice) {
                            viewModel.receiveRemoteMessage(wireMessage, remoteHost)
                        }
                    },
                    onPeerEndpoint = { peer ->
                        viewModel.updateContactEndpoint(
                            userId = peer.userId,
                            endpointHost = peer.host,
                            endpointPort = peer.port,
                            transportLabel = peer.transportLabel,
                            displayName = peer.name,
                            publicKey = peer.publicKey
                        )
                        viewModel.syncPendingForPeer(peer, user, rootSyncEngine)
                    },
                    onBinaryAsset = { token, mediaUrl, mediaSize ->
                        viewModel.bindIncomingBinaryAsset(token, mediaUrl, mediaSize)
                    },
                    onBinaryProgress = { _, _, _ -> },
                    stateVectorProvider = {
                        latestContacts.associate { contact -> contact.userId to contact.lastMsgTime }
                    }
                )
                delay(4_000)
            }
        }
    }

    LaunchedEffect(livePeers, contacts) {
        val user = currentUser ?: return@LaunchedEffect
        livePeers.forEach { peer ->
            val contact = contacts.firstOrNull { it.userId == peer.userId } ?: return@forEach
            if (contact.endpointHost != peer.host || contact.endpointPort != peer.port || !contact.isNearby) {
                viewModel.updateContactEndpoint(
                    userId = peer.userId,
                    endpointHost = peer.host,
                    endpointPort = peer.port,
                    transportLabel = peer.transportLabel,
                    displayName = peer.name,
                    publicKey = peer.publicKey
                )
            }
            viewModel.syncPendingForPeer(peer, user, rootSyncEngine)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            localTransport.stop()
        }
    }

    BackHandler(enabled = activeCall != null || selectedTarget != null) {
        when {
            activeCall != null -> activeCall = null
            selectedTarget != null -> selectedTarget = null
        }
    }

    DisposableEffect(activeCall != null, settings.keepScreenOnInCall) {
        val window = (context as? ComponentActivity)?.window
        if (activeCall != null && settings.keepScreenOnInCall) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    MeshSecureTheme(darkTheme = settings.darkMode) {
        val user = currentUser
        val destination = if (user == null) {
            if (userResolved) RootDestination.Registration else RootDestination.Loading
        } else {
            activeCall?.let { RootDestination.Call(user, it) }
                ?: selectedTarget?.let { RootDestination.Thread(user, it) }
                ?: RootDestination.Home(user)
        }
        AnimatedContent(
            targetState = destination,
            transitionSpec = {
                (slideInHorizontally { it / 8 } + fadeIn()).togetherWith(
                    slideOutHorizontally { -it / 10 } + fadeOut()
                )
            },
            contentKey = { it.key },
            label = "root-screen"
        ) { screen ->
            when (screen) {
                RootDestination.Loading -> StartupScreen()
                RootDestination.Registration -> RegistrationScreen(viewModel)
                is RootDestination.Call -> CallScreen(
                    user = screen.user,
                    call = screen.call,
                    onToggleMute = {
                        val call = activeCall ?: screen.call
                        activeCall = call.copy(muted = !call.muted)
                    },
                    onToggleSpeaker = {
                        val call = activeCall ?: screen.call
                        activeCall = call.copy(speakerEnabled = !call.speakerEnabled)
                    },
                    onEndCall = {
                        val call = activeCall ?: screen.call
                        val durationSec = ((System.currentTimeMillis() - call.startedAt) / 1000L).toInt()
                        viewModel.addCallLog(
                            CallLog(
                                id = UUID.randomUUID().toString(),
                                threadId = call.target.id,
                                threadTitle = call.target.title,
                                participantNames = call.target.participantNames,
                                startedAt = call.startedAt,
                                endedAt = System.currentTimeMillis(),
                                durationSec = durationSec
                            )
                        )
                        activeCall = null
                    }
                )

                is RootDestination.Thread -> ThreadScreen(
                    viewModel = viewModel,
                    user = screen.user,
                    target = screen.target,
                    contacts = contacts,
                    localTransport = localTransport,
                    onBack = { selectedTarget = null },
                    onStartCall = { direct -> activeCall = ActiveCallState(target = direct, startedAt = System.currentTimeMillis()) }
                )

                is RootDestination.Home -> HomeScreen(
                    user = screen.user,
                    contacts = contacts,
                    groups = groups,
                    calls = calls,
                    settings = settings,
                    livePeers = livePeers,
                    localEndpoint = localEndpoint,
                    localEndpoints = localEndpoints,
                    localTransport = localTransport,
                    viewModel = viewModel,
                    onOpenContact = { selectedTarget = ThreadTarget.Direct(it) },
                    onOpenGroup = { selectedTarget = ThreadTarget.GroupThread(it) }
                )
            }
        }
    }
}

@Composable
private fun StartupScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AvatarCircle(label = "blufi", size = 82.dp)
            Text("blufi", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            Text("Preparing local workspace", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RegistrationScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    var fullName by rememberSaveable { mutableStateOf("") }
    var profilePhotoUri by rememberSaveable { mutableStateOf<String?>(null) }
    val seed = rememberSaveable { UUID.randomUUID().toString().takeLast(6) }
    val generatedId = remember(fullName, seed) { generateBlufiId(fullName, seed) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        profilePhotoUri = uri?.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AvatarCircle(label = fullName.ifBlank { "blufi" }, imageUri = profilePhotoUri, size = 82.dp)
        Text(
            text = "blufi",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Offline-first messaging for nearby teams. Create your local profile once, keep your ID on this device, and share it with QR or nearby discovery.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        MeshField(
            value = fullName,
            onValueChange = { fullName = it },
            label = "Display name",
            placeholder = "Amina Noor Rahman",
            leadingIcon = Icons.Rounded.People,
            capitalization = KeyboardCapitalization.Words
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { photoPicker.launch("image/*") }
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MeshAccentSecondary)
                Spacer(modifier = Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Profile photo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (profilePhotoUri == null) "Optional. Shown when people discover you and when you share your reader card."
                        else "Photo selected on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (profilePhotoUri == null) "Add" else "Change",
                    style = MaterialTheme.typography.labelLarge,
                    color = MeshAccent
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Generated blufi ID", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = generatedId,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                    color = MeshAccent
                )
                Text(
                    text = "This ID is what others can save by QR code or nearby discovery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        FilledActionButton(
            text = "Preview reader card",
            enabled = profilePhotoUri != null || fullName.trim().length >= 3,
            onClick = {
                Toast.makeText(context, "Your reader card is ready once you create the profile.", Toast.LENGTH_SHORT).show()
            }
        )
        FilledActionButton(
            text = "Create local profile",
            enabled = fullName.trim().length >= 3,
            onClick = { viewModel.registerLocalUser(fullName.trim(), generatedId, profilePhotoUri) }
        )
    }
}

@Composable
private fun HomeScreen(
    user: User,
    contacts: List<Contact>,
    groups: List<Group>,
    calls: List<CallLog>,
    settings: LocalAppSettings,
    livePeers: List<BlufiRemotePeer>,
    localEndpoint: BlufiLocalEndpoint?,
    localEndpoints: List<BlufiLocalEndpoint>,
    localTransport: BlufiLocalTransport,
    viewModel: MainViewModel,
    onOpenContact: (Contact) -> Unit,
    onOpenGroup: (Group) -> Unit
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(MainTab.Chats) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showCreateGroup by remember { mutableStateOf(false) }
    var showMyQr by remember { mutableStateOf(false) }
    var showManualAdd by remember { mutableStateOf(false) }
    var pendingReaderContact by remember { mutableStateOf<PendingReaderContact?>(null) }
    var nearbyManager by remember { mutableStateOf<NearbyDiscoveryManager?>(null) }
    var nearbyPeers by remember { mutableStateOf<List<NearbyPeer>>(emptyList()) }
    var wifiDirectState by remember { mutableStateOf(WifiDirectConnectionState()) }
    var lastBackPressAt by remember { mutableStateOf(0L) }

    fun ensureNearbyManager(): NearbyDiscoveryManager {
        return nearbyManager ?: NearbyDiscoveryManager(context.applicationContext).also {
            nearbyManager = it
        }
    }

    LaunchedEffect(nearbyManager) {
        nearbyManager?.peers?.collect { nearbyPeers = it }
    }

    LaunchedEffect(nearbyManager) {
        nearbyManager?.wifiConnectionState?.collect { wifiDirectState = it }
    }

    LaunchedEffect(wifiDirectState, user.userId) {
        if (!wifiDirectState.connected || !wifiDirectState.groupFormed) return@LaunchedEffect
        localTransport.setWifiDirectTopology(wifiDirectState.isGroupOwner)
        if (wifiDirectState.isGroupOwner) {
            Log.d("BlufiRoot", "Wi-Fi Direct: acting as Group Owner. Broadcasting endpoint now.")
            localTransport.broadcastNow()
        } else {
            val groupOwnerHost = wifiDirectState.groupOwnerHost ?: run {
                Log.w("BlufiRoot", "Wi-Fi Direct: group formed but groupOwnerHost is null. Waiting for next state update.")
                return@LaunchedEffect
            }
            val retryScheduleMs = listOf(600L, 1_500L, 3_000L, 5_000L, 8_000L)
            var announced = false
            for ((attempt, waitMs) in retryScheduleMs.withIndex()) {
                delay(waitMs)
                val endpoint = localTransport.currentEndpoint()
                Log.d(
                    "BlufiRoot",
                    "Wi-Fi Direct client announce attempt ${attempt + 1}/${retryScheduleMs.size}, endpoint=${endpoint?.host ?: "null (DHCP pending)"}, GO=$groupOwnerHost"
                )
                if (endpoint == null) continue
                announced = localTransport.announceToGroupOwner(groupOwnerHost, user.userId, user.name)
                if (announced) {
                    Log.d("BlufiRoot", "Wi-Fi Direct client announced to GO $groupOwnerHost as ${endpoint.host}:${endpoint.port}")
                    break
                }
                Log.w("BlufiRoot", "Wi-Fi Direct client announce attempt ${attempt + 1} failed; retrying.")
            }
            if (!announced) {
                Log.e(
                    "BlufiRoot",
                    "Wi-Fi Direct client exhausted announce attempts to GO $groupOwnerHost. UDP beacon fallback remains active; verify multicast permission if discovery still fails."
                )
            }
        }
    }

    DisposableEffect(nearbyManager) {
        onDispose {
            nearbyManager?.cleanup()
        }
    }

    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val payload = result.contents?.let(::parseBlufiQrPayload)
        if (payload == null) {
            Toast.makeText(context, "This QR code is not a blufi reader card.", Toast.LENGTH_SHORT).show()
        } else {
            pendingReaderContact = payload.toPendingContact()
        }
    }

    val filteredContacts = remember(contacts, searchQuery) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        if (query.isBlank()) contacts else contacts.filter {
            it.displayName.lowercase(Locale.getDefault()).contains(query) ||
                it.userId.lowercase(Locale.getDefault()).contains(query) ||
                it.transportLabel.lowercase(Locale.getDefault()).contains(query)
        }
    }
    val filteredGroups = remember(groups, searchQuery) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        if (query.isBlank()) groups else groups.filter {
            it.name.lowercase(Locale.getDefault()).contains(query) ||
                it.memberNames.any { member -> member.lowercase(Locale.getDefault()).contains(query) }
        }
    }
    val filteredCalls = remember(calls, searchQuery) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        if (query.isBlank()) calls else calls.filter {
            it.threadTitle.lowercase(Locale.getDefault()).contains(query) ||
                it.participantNames.any { name -> name.lowercase(Locale.getDefault()).contains(query) }
        }
    }
    val filteredNearbyPeers = remember(nearbyPeers, searchQuery) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        if (query.isBlank()) nearbyPeers else nearbyPeers.filter {
            it.displayName.lowercase(Locale.getDefault()).contains(query) ||
                it.address.lowercase(Locale.getDefault()).contains(query) ||
                it.transportLabel.lowercase(Locale.getDefault()).contains(query)
        }
    }
    val filteredLivePeers = remember(livePeers, searchQuery) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        if (query.isBlank()) livePeers else livePeers.filter {
            it.name.lowercase(Locale.getDefault()).contains(query) ||
                it.userId.lowercase(Locale.getDefault()).contains(query) ||
                it.host.lowercase(Locale.getDefault()).contains(query)
        }
    }

    BackHandler(enabled = true) {
        when {
            pendingReaderContact != null -> pendingReaderContact = null
            showManualAdd -> showManualAdd = false
            showMyQr -> showMyQr = false
            showCreateGroup -> showCreateGroup = false
            searchQuery.isNotBlank() -> searchQuery = ""
            currentTab != MainTab.Chats -> currentTab = MainTab.Chats
            System.currentTimeMillis() - lastBackPressAt > 1600L -> {
                lastBackPressAt = System.currentTimeMillis()
                Toast.makeText(context, "You are on the main screen", Toast.LENGTH_SHORT).show()
            }
        }
    }

    DisposableEffect(currentTab, settings.autoScanNearby) {
        if (currentTab == MainTab.Reader && settings.autoScanNearby) {
            ensureNearbyManager().startDiscovery(foreground = true)
        }
        onDispose {
            nearbyManager?.stopDiscovery()
        }
    }

    if (showCreateGroup) {
        CreateGroupDialog(
            contacts = contacts.filter { it.isNearby },
            onDismiss = { showCreateGroup = false },
            onCreate = { name, members ->
                viewModel.createGroup(name, members)
                showCreateGroup = false
                currentTab = MainTab.Groups
            }
        )
    }
    if (showMyQr) {
        MyReaderQrDialog(
            user = user,
            sharePhoto = settings.shareProfilePhoto,
            endpoint = localEndpoint,
            endpoints = localEndpoints,
            publicKey = localTransport.identityPublicKey,
            onDismiss = { showMyQr = false }
        )
    }
    if (showManualAdd) {
        ManualIdAddDialog(
            onDismiss = { showManualAdd = false },
            onSave = { displayName, userId ->
                viewModel.addContact(
                    sourceName = displayName,
                    savedName = displayName,
                    userId = userId,
                    transportLabel = "Reader ID",
                    isNearby = false
                )
                showManualAdd = false
                currentTab = MainTab.Chats
            }
        )
    }
    pendingReaderContact?.let { pending ->
        SaveReaderContactDialog(
            contact = pending,
            onDismiss = { pendingReaderContact = null },
            onSave = { savedName ->
                viewModel.addContact(
                    sourceName = pending.sourceName,
                    savedName = savedName,
                    userId = pending.userId,
                    transportLabel = pending.transportLabel,
                    isNearby = pending.isNearby,
                    profilePic = pending.profilePic,
                    endpointHost = pending.endpointHost,
                    endpointPort = pending.endpointPort,
                    endpointHosts = pending.endpointHosts,
                    bluetoothAddress = pending.bluetoothAddress,
                    publicKey = pending.publicKey
                )
                pendingReaderContact = null
                currentTab = MainTab.Chats
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HomeHeader(user = user, searchQuery = searchQuery, onSearchChange = { searchQuery = it })
        },
        floatingActionButton = {
            if (currentTab == MainTab.Groups) {
                FloatingActionButton(
                    onClick = { showCreateGroup = true },
                    containerColor = MeshAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            UserOverviewCard(user = user, groupsCount = groups.size, callsCount = calls.size)
            Spacer(modifier = Modifier.height(14.dp))
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    if (settings.smoothMotion) {
                        (slideInHorizontally { it / 12 } + fadeIn()).togetherWith(
                            slideOutHorizontally { -it / 12 } + fadeOut()
                        )
                    } else {
                        fadeIn().togetherWith(fadeOut())
                    }
                },
                label = "home-tab"
            ) { tab ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (searchQuery.isNotBlank() && tab != MainTab.Reader) {
                        item { SectionTitle("Search results") }
                        items(filteredContacts) { contact ->
                            ContactResultRow(contact = contact, showTransport = settings.showTransportInSearch, onClick = { onOpenContact(contact) })
                        }
                        items(filteredGroups) { group ->
                            GroupRow(group = group, onClick = { onOpenGroup(group) })
                        }
                    } else {
                        when (tab) {
                            MainTab.Chats -> {
                                item { FeatureCard("Fast nearby threads", "Conversations stay local, smooth, and ready for the next time your devices are close again.") }
                                items(contacts) { contact ->
                                    ChatRow(contact = contact, onClick = { onOpenContact(contact) })
                                }
                            }

                            MainTab.Groups -> {
                                item { CreateGroupHint(onCreate = { showCreateGroup = true }) }
                                items(groups) { group ->
                                    GroupRow(group = group, onClick = { onOpenGroup(group) })
                                }
                            }

                            MainTab.Reader -> {
                                item {
                                    ReaderPanel(
                                        user = user,
                                        settings = settings,
                                        wifiDirectState = wifiDirectState,
                                        livePeers = filteredLivePeers,
                                        nearbyPeers = filteredNearbyPeers,
                                        savedContacts = filteredContacts,
                                        onShowMyQr = { showMyQr = true },
                                        onScanQr = {
                                            qrScanner.launch(
                                                ScanOptions().apply {
                                                    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                                    setPrompt("Scan a blufi reader card")
                                                    setBeepEnabled(false)
                                                    setOrientationLocked(false)
                                                }
                                            )
                                        },
                                        onOpenManualAdd = { showManualAdd = true },
                                        onRefreshNearby = {
                                            ensureNearbyManager().requestImmediateScan()
                                        },
                                        onConnectNearbyPeer = { peer ->
                                            ensureNearbyManager().connect(peer)
                                        },
                                        onSelectLivePeer = { peer ->
                                            pendingReaderContact = peer.toPendingContact()
                                        },
                                        onSelectNearbyPeer = { peer ->
                                            pendingReaderContact = peer.toPendingContact()
                                        },
                                        onOpenContact = onOpenContact
                                    )
                                }
                            }

                            MainTab.Calls -> {
                                item { FeatureCard("Voice call history", "Calls are logged locally with duration and participants for a clean offline audit trail.") }
                                items(filteredCalls.ifEmpty { calls }) { call ->
                                    CallLogRow(call = call)
                                }
                            }

                            MainTab.Settings -> {
                                item { SettingsPanel(settings = settings, viewModel = viewModel) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadScreen(
    viewModel: MainViewModel,
    user: User,
    target: ThreadTarget,
    contacts: List<Contact>,
    localTransport: BlufiLocalTransport,
    onBack: () -> Unit,
    onStartCall: (ThreadTarget.Direct) -> Unit
) {
    val context = LocalContext.current
    val syncEngine = remember(localTransport) { P2pSyncEngine(context.applicationContext, localTransport) }
    val messages by viewModel.getMessagesForChat(target.id).collectAsState(initial = emptyList())
    val calls by viewModel.getCallsForThread(target.id).collectAsState(initial = emptyList())

    LaunchedEffect(messages.size) {
        messages.filter { !it.isMine && user.name !in it.seenBy }.forEach { message ->
            viewModel.markMessageSeen(message.id, listOf(user.name))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    AvatarCircle(
                        label = target.title,
                        imageUri = if (target is ThreadTarget.Direct) target.contact.profilePic else null
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(target.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(target.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AssistChip(
                        onClick = {},
                        label = { Text("Offline") },
                        leadingIcon = { Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    if (target is ThreadTarget.Direct) {
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(onClick = { onStartCall(target) }) {
                            Icon(Icons.Rounded.Call, contentDescription = "Voice call")
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    ThreadHeroCard(target = target, lastCall = calls.firstOrNull())
                }
                if (messages.isEmpty()) {
                    item {
                        EmptyThreadCard(
                            title = "Start the conversation",
                            subtitle = "Share a message, image, location, poll, or voice note. Everything is stored locally and renders from the app backend."
                        )
                    }
                }
                itemsIndexed(messages) { index, message ->
                    if (index == 0 || !sameDay(messages[index - 1].timestamp, message.timestamp)) {
                        DayDivider(message.timestamp)
                    }
                    MessageBubble(
                        message = message,
                        showSeenBy = target.isGroup,
                        currentUserName = user.name,
                        onVote = { optionIndex ->
                            viewModel.voteOnPoll(message.id, optionIndex, user.name)
                            Toast.makeText(context, "Vote saved locally", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }

            ComposerBar(
                target = target,
                user = user,
                onSend = { message ->
                    viewModel.sendMessageAndSync(
                        message = message,
                        sender = user,
                        recipients = deliveryContacts(target, contacts),
                        thread = P2pThreadDescriptor(
                            id = target.id,
                            name = target.title,
                            isGroup = target.isGroup
                        ),
                        syncEngine = syncEngine
                    )
                }
            )
        }
    }
}

@Composable
private fun CallScreen(
    user: User,
    call: ActiveCallState,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEndCall: () -> Unit
) {
    var elapsed by remember { mutableIntStateOf(0) }

    LaunchedEffect(call.startedAt) {
        while (true) {
            elapsed = ((System.currentTimeMillis() - call.startedAt) / 1000L).toInt()
            delay(1000)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.background)))
                .padding(24.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AssistChip(
                onClick = {},
                label = { Text("blufi voice call") },
                leadingIcon = { Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            Spacer(modifier = Modifier.height(40.dp))
            AvatarCircle(call.target.title, call.target.contact.profilePic, size = 120.dp)
            Spacer(modifier = Modifier.height(18.dp))
            Text(call.target.title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(call.target.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Connected as ${user.userId}", style = MaterialTheme.typography.bodySmall, color = MeshAccent)
            Spacer(modifier = Modifier.height(12.dp))
            Text(formatDuration(elapsed), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)

            Spacer(modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                CallControl(icon = Icons.Rounded.Mic, label = if (call.muted) "Unmute" else "Mute", active = call.muted, onClick = onToggleMute)
                CallControl(icon = Icons.Rounded.Speaker, label = if (call.speakerEnabled) "Speaker" else "Earpiece", active = call.speakerEnabled, onClick = onToggleSpeaker)
                CallControl(icon = Icons.Rounded.Call, label = "End", active = true, danger = true, onClick = onEndCall)
            }
        }
    }
}

@Composable
private fun HomeHeader(user: User, searchQuery: String, onSearchChange: (String) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarCircle("b", user.profilePic, size = 46.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("blufi", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(user.userId, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = MeshAccent)
                }
                AssistChip(
                    onClick = {},
                    label = { Text("Offline only") },
                    leadingIcon = { Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            SearchField(searchQuery, onSearchChange)
        }
    }
}

@Composable
private fun UserOverviewCard(user: User, groupsCount: Int, callsCount: Int) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarCircle(user.name, user.profilePic)
                Spacer(modifier = Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(user.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(user.userId, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = MeshAccent)
                }
                AssistChip(
                    onClick = {},
                    label = { Text("QR ready") },
                    leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricPill("Groups", groupsCount.toString())
                MetricPill("Calls", callsCount.toString())
                MetricPill("Mode", "Offline")
            }
        }
    }
}

@Composable
private fun FeatureCard(title: String, subtitle: String) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ChatRow(contact: Contact, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarCircle(contact.displayName, contact.profilePic)
            Spacer(modifier = Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(contact.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(contact.lastMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(contact.lastMsgTime.toShortTime(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (contact.transportLabel.contains("Wi-Fi", ignoreCase = true)) Icons.Rounded.Wifi else Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = if (contact.canSendLocally || contact.isNearby) MeshSuccess else MeshWarning,
                        modifier = Modifier.size(14.dp)
                    )
                    if (contact.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Badge(containerColor = MeshAccent) { Text(contact.unreadCount.toString()) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactResultRow(contact: Contact, showTransport: Boolean, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarCircle(contact.displayName, contact.profilePic)
            Spacer(modifier = Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(contact.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(contact.userId, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = MeshAccent)
                if (showTransport) {
                    Text(
                        text = when {
                            !contact.bluetoothAddress.isNullOrBlank() -> "Bluetooth ready at ${contact.bluetoothAddress}"
                            contact.canSendLocally -> "${contact.transportLabel} ready at ${contact.endpointHost ?: contact.endpointHosts.firstOrNull()}:${contact.endpointPort}"
                            contact.isNearby -> "${contact.transportLabel} discovered"
                            else -> "${contact.transportLabel} not nearby"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (contact.canSendLocally || contact.isNearby) MeshSuccess else MeshWarning
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupRow(group: Group, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(MeshAccentGradient, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(group.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(group.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(group.lastMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (group.unreadCount > 0) {
                Badge(containerColor = MeshAccent) { Text(group.unreadCount.toString()) }
            }
        }
    }
}

@Composable
private fun CallLogRow(call: CallLog) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MeshAccent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Call, contentDescription = null, tint = MeshAccentSecondary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(call.threadTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "${call.participantNames.joinToString(", ")}  |  ${formatDuration(call.durationSec)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(call.startedAt.toShortTime(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ThreadHeroCard(target: ThreadTarget, lastCall: CallLog?) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (target.isGroup) "Persistent offline group" else "Local secure thread",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (target.isGroup) {
                    "This group remains available locally, so you can return tomorrow and continue the same discussion."
                } else {
                    "This thread supports text, real image attachments, documents, MP3, polls, location sharing, and voice calls."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (lastCall != null) {
                AssistChip(
                    onClick = {},
                    label = { Text("Last call ${formatDuration(lastCall.durationSec)}") },
                    leadingIcon = { Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }
    }
}

@Composable
private fun EmptyThreadCard(title: String, subtitle: String) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ComposerBar(
    target: ThreadTarget,
    user: User,
    onSend: (Message) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voiceController = remember { VoiceNoteController(context.applicationContext) }
    var text by rememberSaveable(target.id) { mutableStateOf("") }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var recordingStartedAt by remember { mutableStateOf<Long?>(null) }
    var recordingElapsed by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            voiceController.cleanup()
        }
    }

    LaunchedEffect(recordingStartedAt) {
        while (recordingStartedAt != null) {
            recordingElapsed = ((System.currentTimeMillis() - (recordingStartedAt ?: 0L)) / 1000L).toInt()
            delay(250)
        }
        recordingElapsed = 0
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { picked ->
            resolvePickedAsset(context, picked)?.let { asset ->
                onSend(
                    Message(
                        id = UUID.randomUUID().toString(),
                        chatId = target.id,
                        senderId = user.userId,
                        senderName = user.name,
                        text = asset.name,
                        timestamp = System.currentTimeMillis(),
                        status = MessageStatus.SENT,
                        isMine = true,
                        type = "image",
                        mediaUrl = asset.uri,
                        mediaName = asset.name,
                        mediaSize = asset.size
                    )
                )
            }
        }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { picked ->
            resolvePickedAsset(context, picked)?.let { asset ->
                onSend(
                    Message(
                        id = UUID.randomUUID().toString(),
                        chatId = target.id,
                        senderId = user.userId,
                        senderName = user.name,
                        text = asset.name,
                        timestamp = System.currentTimeMillis(),
                        status = MessageStatus.SENT,
                        isMine = true,
                        type = "mp3",
                        mediaUrl = asset.uri,
                        mediaName = asset.name,
                        mediaSize = asset.size
                    )
                )
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { picked ->
            resolvePickedAsset(context, picked)?.let { asset ->
                onSend(
                    Message(
                        id = UUID.randomUUID().toString(),
                        chatId = target.id,
                        senderId = user.userId,
                        senderName = user.name,
                        text = asset.name,
                        timestamp = System.currentTimeMillis(),
                        status = MessageStatus.SENT,
                        isMine = true,
                        type = "file",
                        mediaUrl = asset.uri,
                        mediaName = asset.name,
                        mediaSize = asset.size
                    )
                )
            }
        }
    }

    if (showPollDialog) {
        PollComposerDialog(
            onDismiss = { showPollDialog = false },
            onCreate = { question, options ->
                onSend(
                    Message(
                        id = UUID.randomUUID().toString(),
                        chatId = target.id,
                        senderId = user.userId,
                        senderName = user.name,
                        text = question,
                        timestamp = System.currentTimeMillis(),
                        status = MessageStatus.SENT,
                        isMine = true,
                        type = "poll",
                        pollOptions = options
                    )
                )
                showPollDialog = false
            }
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .navigationBarsPadding()
            .imePadding(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column {
            if (recordingStartedAt != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(MaterialTheme.colorScheme.error, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Recording ${formatDuration(recordingElapsed)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Release to send",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (showAttachmentMenu) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AttachmentChip("Image", Icons.Rounded.Image) {
                        imagePicker.launch("image/*")
                        showAttachmentMenu = false
                    }
                    AttachmentChip("File", Icons.Rounded.Description) {
                        filePicker.launch("*/*")
                        showAttachmentMenu = false
                    }
                    AttachmentChip("MP3", Icons.Rounded.MusicNote) {
                        audioPicker.launch("audio/*")
                        showAttachmentMenu = false
                    }
                    AttachmentChip("Location", Icons.Rounded.LocationOn) {
                        scope.launch {
                            val location = readLastKnownLocation(context)
                            if (location != null) {
                                onSend(
                                    Message(
                                        id = UUID.randomUUID().toString(),
                                        chatId = target.id,
                                        senderId = user.userId,
                                        senderName = user.name,
                                        text = "Shared location",
                                        timestamp = System.currentTimeMillis(),
                                        status = MessageStatus.SENT,
                                        isMine = true,
                                        type = "location",
                                        latitude = location.latitude,
                                        longitude = location.longitude,
                                        locationLabel = location.label
                                    )
                                )
                            } else {
                                Toast.makeText(context, "Location unavailable on this device right now", Toast.LENGTH_SHORT).show()
                            }
                        }
                        showAttachmentMenu = false
                    }
                    AttachmentChip("Poll", Icons.Rounded.BarChart) {
                        showPollDialog = true
                        showAttachmentMenu = false
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showAttachmentMenu = !showAttachmentMenu }) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = "Attachments")
                }
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
                    decorationBox = { inner ->
                        if (text.isBlank()) {
                            Text(
                                text = if (target.isGroup) "Message the group..." else "Message ${target.title}...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        inner()
                    }
                )
                if (text.isBlank()) {
                    HoldToRecordButton(
                        isRecording = recordingStartedAt != null,
                        onPressStart = {
                            val started = voiceController.startRecording()
                            if (started) {
                                recordingStartedAt = System.currentTimeMillis()
                                showAttachmentMenu = false
                            } else {
                                Toast.makeText(context, "Microphone is unavailable right now", Toast.LENGTH_SHORT).show()
                            }
                            started
                        },
                        onPressEnd = {
                            val recorded = voiceController.stopRecording()
                            val durationMs = (System.currentTimeMillis() - (recordingStartedAt ?: System.currentTimeMillis()))
                            recordingStartedAt = null
                            if (recorded == null || durationMs < 700L) {
                                Toast.makeText(context, "Hold a little longer to send a voice note", Toast.LENGTH_SHORT).show()
                            } else {
                                onSend(
                                    recorded.toVoiceMessage(
                                        chatId = target.id,
                                        senderId = user.userId,
                                        senderName = user.name
                                    )
                                )
                            }
                        }
                    )
                } else {
                    FloatingActionButton(
                        onClick = {
                            onSend(
                                Message(
                                    id = UUID.randomUUID().toString(),
                                    chatId = target.id,
                                    senderId = user.userId,
                                    senderName = user.name,
                                    text = text.trim(),
                                    timestamp = System.currentTimeMillis(),
                                    status = MessageStatus.SENT,
                                    isMine = true
                                )
                            )
                            text = ""
                        },
                        containerColor = MeshAccent,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: Message,
    showSeenBy: Boolean,
    currentUserName: String,
    onVote: (Int) -> Unit
) {
    val bubbleColor = if (message.isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface
    val alignment = if (message.isMine) Alignment.End else Alignment.Start

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = alignment) {
        Surface(shape = RoundedCornerShape(22.dp), color = bubbleColor) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!message.isMine) {
                    Text(message.senderName, style = MaterialTheme.typography.bodySmall, color = MeshAccentSecondary)
                }
                when (message.type) {
                    "image" -> ImageMessageBody(message)
                    "file" -> AttachmentBody(Icons.Rounded.Description, message.mediaName ?: "File", formatFileSize(message.mediaSize), textColor)
                    "mp3" -> AttachmentBody(Icons.Rounded.MusicNote, message.mediaName ?: "MP3", formatFileSize(message.mediaSize), textColor)
                    "voice" -> VoiceMessageBody(message = message, textColor = textColor)
                    "location" -> LocationBody(message, textColor)
                    "poll" -> PollBody(message = message, currentUserName = currentUserName, onVote = onVote)
                    else -> Text(message.text, style = MaterialTheme.typography.bodyLarge, color = textColor)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(message.timestamp.toShortTime(), style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.76f))
                    if (message.isMine) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (message.status == MessageStatus.SEEN) Icons.Rounded.DoneAll else Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (message.status == MessageStatus.SEEN) MeshSuccess else textColor.copy(alpha = 0.76f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        if (showSeenBy && message.isMine && message.seenBy.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Seen by ${message.seenBy.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ImageMessageBody(message: Message) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AsyncImage(
            model = message.mediaUrl,
            contentDescription = message.mediaName,
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            contentScale = ContentScale.Crop
        )
        Text(
            text = message.mediaName ?: "Image",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AttachmentBody(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    textColor: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = textColor)
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.labelLarge, color = textColor)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.76f))
        }
    }
}

@Composable
private fun VoiceMessageBody(message: Message, textColor: Color) {
    val context = LocalContext.current
    val voiceController = remember { VoiceNoteController(context.applicationContext) }
    val durationMs = remember(message.mediaUrl) { readAudioDurationMs(context, message.mediaUrl) }
    var isPlaying by remember(message.id) { mutableStateOf(false) }

    DisposableEffect(message.id) {
        onDispose {
            voiceController.stopPlayback()
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = MeshAccent.copy(alpha = 0.14f)
        ) {
            IconButton(
                onClick = {
                    if (isPlaying) {
                        voiceController.stopPlayback()
                        isPlaying = false
                    } else {
                        val uri = message.mediaUrl
                        if (!uri.isNullOrBlank()) {
                            isPlaying = true
                            voiceController.play(uri) { isPlaying = false }
                        }
                    }
                },
                modifier = Modifier.size(42.dp)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Play voice note", tint = textColor)
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                message.mediaName ?: "Voice note",
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                durationMs?.let { formatDuration((it / 1000L).toInt()) } ?: formatVoiceSize(message.mediaSize),
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.76f)
            )
        }
    }
}

@Composable
private fun LocationBody(message: Message, textColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = textColor)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(message.locationLabel ?: "Current location", style = MaterialTheme.typography.labelLarge, color = textColor)
                Text(
                    "${message.latitude?.formatCoord()}, ${message.longitude?.formatCoord()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor.copy(alpha = 0.76f)
                )
            }
        }
    }
}

@Composable
private fun PollBody(message: Message, currentUserName: String, onVote: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(message.text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        message.pollOptions.forEachIndexed { index, option ->
            val voters = message.pollVotes[index].orEmpty()
            FilterChip(
                selected = currentUserName in voters,
                onClick = { onVote(index) },
                label = { Text("$option (${voters.size})") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MeshAccent.copy(alpha = 0.18f)
                )
            )
        }
    }
}

@Composable
private fun SettingsPanel(settings: LocalAppSettings, viewModel: MainViewModel) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Professional settings", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Only the controls that directly improve comfort, discovery, and daily use stay here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingRow(
                icon = if (settings.darkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                title = "Dark mode",
                subtitle = "Switches the whole app theme instantly.",
                checked = settings.darkMode,
                onCheckedChange = viewModel::setDarkMode
            )
            SettingRow(
                icon = Icons.Rounded.Refresh,
                title = "Smooth transitions",
                subtitle = "Keeps screen and tab movement soft and polished.",
                checked = settings.smoothMotion,
                onCheckedChange = viewModel::setSmoothMotion
            )
            SettingRow(
                icon = Icons.Rounded.Search,
                title = "Auto-scan nearby devices",
                subtitle = "Starts Bluetooth and Wi-Fi Direct discovery when you open Reader.",
                checked = settings.autoScanNearby,
                onCheckedChange = viewModel::setAutoScanNearby
            )
            SettingRow(
                icon = Icons.Rounded.People,
                title = "Share my photo in Reader",
                subtitle = "Shows your profile image on your personal reader card when enabled.",
                checked = settings.shareProfilePhoto,
                onCheckedChange = viewModel::setShareProfilePhoto
            )
            SettingRow(
                icon = Icons.Rounded.Visibility,
                title = "Show transport in search",
                subtitle = "Adds Bluetooth or Wi-Fi Direct labels under contact results.",
                checked = settings.showTransportInSearch,
                onCheckedChange = viewModel::setShowTransportInSearch
            )
            SettingRow(
                icon = Icons.Rounded.Call,
                title = "Keep screen awake in call",
                subtitle = "Stops the display from sleeping while the call screen is open.",
                checked = settings.keepScreenOnInCall,
                onCheckedChange = viewModel::setKeepScreenOnInCall
            )
            SettingRow(
                icon = Icons.Rounded.Save,
                title = "Save picked media locally",
                subtitle = "Keeps image, file, and audio selections ready inside local conversations.",
                checked = settings.saveToGallery,
                onCheckedChange = viewModel::setSaveToGallery
            )
        }
    }
}

@Composable
private fun SettingRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MeshAccentSecondary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ReaderPanel(
    user: User,
    settings: LocalAppSettings,
    wifiDirectState: WifiDirectConnectionState,
    livePeers: List<BlufiRemotePeer>,
    nearbyPeers: List<NearbyPeer>,
    savedContacts: List<Contact>,
    onShowMyQr: () -> Unit,
    onScanQr: () -> Unit,
    onOpenManualAdd: () -> Unit,
    onRefreshNearby: () -> Unit,
    onConnectNearbyPeer: (NearbyPeer) -> Unit,
    onSelectLivePeer: (BlufiRemotePeer) -> Unit,
    onSelectNearbyPeer: (NearbyPeer) -> Unit,
    onOpenContact: (Contact) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FeatureCard(
            title = "Reader",
            subtitle = "Everything related to finding, scanning, saving, and opening nearby contacts lives here."
        )
        FeatureCard(
            title = "Wi-Fi Direct",
            subtitle = wifiDirectState.statusLabel
        )
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvatarCircle(user.name, if (settings.shareProfilePhoto) user.profilePic else null, size = 56.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(user.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(user.userId, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = MeshAccent)
                    }
                    AssistChip(
                        onClick = onShowMyQr,
                        label = { Text("My QR") },
                        leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReaderActionChip("Scan QR", Icons.Rounded.QrCodeScanner, onScanQr)
                    ReaderActionChip("Add by ID", Icons.Rounded.PersonAdd, onOpenManualAdd)
                    ReaderActionChip("Refresh nearby", Icons.Rounded.Refresh, onRefreshNearby)
                }
            }
        }

        SectionTitle("Live blufi endpoints")
        if (livePeers.isEmpty()) {
            FeatureCard("No blufi apps detected", "Keep blufi open on the other Android device and connect both devices on the same Wi-Fi Direct or local link.")
        } else {
            livePeers.forEach { peer ->
                LivePeerRow(peer = peer, onSave = { onSelectLivePeer(peer) })
            }
        }

        SectionTitle("Saved contacts")
        if (savedContacts.isEmpty()) {
            FeatureCard("No saved contacts yet", "Use QR, user ID, or nearby Android discovery to save people with the exact name you want.")
        } else {
            savedContacts.forEach { contact ->
                ContactResultRow(contact = contact, showTransport = settings.showTransportInSearch, onClick = { onOpenContact(contact) })
            }
        }

        SectionTitle("Nearby Android devices")
        if (nearbyPeers.isEmpty()) {
            FeatureCard("Nothing nearby right now", "Open Reader near another Android device with Bluetooth or Wi-Fi Direct available, then refresh discovery.")
        } else {
            nearbyPeers.forEach { peer ->
                NearbyPeerRow(
                    peer = peer,
                    onConnect = { onConnectNearbyPeer(peer) },
                    onSave = { onSelectNearbyPeer(peer) }
                )
            }
        }
    }
}

@Composable
private fun ReaderActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
    )
}

@Composable
private fun NearbyPeerRow(peer: NearbyPeer, onConnect: () -> Unit, onSave: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarCircle(peer.displayName, size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(peer.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    deriveUserIdFromPeer(peer),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MeshAccent
                )
                Text(
                    "${peer.transportLabel}  |  ${peer.signalLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (peer.transportLabel.contains("Wi-Fi", ignoreCase = true)) {
                    TextButton(onClick = onConnect) { Text("Connect") }
                }
                TextButton(onClick = onSave) { Text("Save") }
            }
        }
    }
}

@Composable
private fun LivePeerRow(peer: BlufiRemotePeer, onSave: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarCircle(peer.name, size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(peer.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    peer.userId,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MeshAccent
                )
                Text(
                    "${peer.transportLabel}  |  ${peer.host}:${peer.port}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MeshSuccess
                )
            }
            TextButton(onClick = onSave) { Text("Save") }
        }
    }
}

@Composable
private fun MyReaderQrDialog(
    user: User,
    sharePhoto: Boolean,
    endpoint: BlufiLocalEndpoint?,
    endpoints: List<BlufiLocalEndpoint>,
    publicKey: String?,
    onDismiss: () -> Unit
) {
    val endpointHosts = remember(endpoints, endpoint) {
        (endpoints.map { it.host } + listOfNotNull(endpoint?.host)).distinct()
    }
    val bitmap = remember(user.name, user.userId, endpoint, endpointHosts, publicKey) {
        generateQrBitmap(
            buildBlufiQrPayload(
                name = user.name,
                userId = user.userId,
                endpointHost = endpoint?.host,
                endpointPort = endpoint?.port ?: BlufiLocalTransport.TCP_PORT,
                endpointHosts = endpointHosts,
                publicKey = publicKey
            ),
            720
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text("My reader card") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvatarCircle(user.name, if (sharePhoto) user.profilePic else null, size = 72.dp)
                Text(user.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(user.userId, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = MeshAccent)
                ComposeImage(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "blufi QR code",
                    modifier = Modifier.size(220.dp)
                )
                Text(
                    text = endpoint?.let { "Includes ${endpointHosts.size.coerceAtLeast(1)} local receive route(s), including ${it.host}:${it.port}, so saved contacts can message you over Wi-Fi Direct or Bluetooth fallback." }
                        ?: "Connect to Wi-Fi Direct or a local link first, then reopen this QR to include a receive endpoint.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    )
}

@Composable
private fun ManualIdAddDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var userId by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onSave(displayName.trim(), userId.trim().uppercase(Locale.getDefault())) },
                enabled = displayName.trim().length >= 2 && userId.trim().uppercase(Locale.getDefault()).startsWith("BLU-")
            ) { Text("Save contact") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Add by user ID") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Save as") }
                )
                OutlinedTextField(
                    value = userId,
                    onValueChange = { userId = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("blufi ID") },
                    placeholder = { Text("BLU-4821Q") }
                )
            }
        }
    )
}

@Composable
private fun SaveReaderContactDialog(
    contact: PendingReaderContact,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var savedName by rememberSaveable(contact.userId) { mutableStateOf(contact.suggestedName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onSave(savedName.trim()) },
                enabled = savedName.trim().length >= 2
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Save contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(contact.sourceName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(contact.userId, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = MeshAccent)
                Text(contact.transportLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!contact.endpointHost.isNullOrBlank() && contact.endpointPort > 0) {
                    Text(
                        (contact.endpointHosts.ifEmpty { listOf(contact.endpointHost) })
                            .filterNotNull()
                            .distinct()
                            .joinToString("  |  ") { "$it:${contact.endpointPort}" },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MeshSuccess
                    )
                }
                contact.bluetoothAddress?.let { address ->
                    Text(
                        "Bluetooth $address",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MeshSuccess
                    )
                }
                OutlinedTextField(
                    value = savedName,
                    onValueChange = { savedName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Save this contact as") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) }
                )
            }
        }
    )
}

@Composable
private fun CreateGroupHint(onCreate: () -> Unit) {
    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Create professional local groups", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Pick nearby people, name the group, and the thread stays available next time the team meets.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onCreate) { Text("New group") }
        }
    }
}

@Composable
private fun CreateGroupDialog(
    contacts: List<Contact>,
    onDismiss: () -> Unit,
    onCreate: (String, List<Contact>) -> Unit
) {
    var groupName by rememberSaveable { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onCreate(groupName.trim(), contacts.filter { it.id in selectedIds }) },
                enabled = groupName.isNotBlank() && selectedIds.isNotEmpty()
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Create offline group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = groupName, onValueChange = { groupName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Group name") })
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contacts.forEach { contact ->
                        FilterChip(
                            selected = contact.id in selectedIds,
                            onClick = {
                                selectedIds = if (contact.id in selectedIds) selectedIds - contact.id else selectedIds + contact.id
                            },
                            label = { Text(contact.displayName) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MeshAccent.copy(alpha = 0.16f))
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun PollComposerDialog(
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit
) {
    var question by rememberSaveable { mutableStateOf("") }
    var optionA by rememberSaveable { mutableStateOf("") }
    var optionB by rememberSaveable { mutableStateOf("") }
    var optionC by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            val options = listOf(optionA, optionB, optionC).map { it.trim() }.filter { it.isNotBlank() }
            TextButton(
                onClick = { onCreate(question.trim(), options) },
                enabled = question.isNotBlank() && options.size >= 2
            ) { Text("Send poll") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Create poll") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = question, onValueChange = { question = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Question") })
                OutlinedTextField(value = optionA, onValueChange = { optionA = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Option 1") })
                OutlinedTextField(value = optionB, onValueChange = { optionB = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Option 2") })
                OutlinedTextField(value = optionC, onValueChange = { optionC = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Option 3 (optional)") })
            }
        }
    )
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(10.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
                singleLine = true,
                decorationBox = { inner ->
                    if (value.isBlank()) {
                        Text(
                            "Search by name, ID, Bluetooth, or Wi-Fi Direct",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    inner()
                }
            )
        }
    }
}

@Composable
private fun AttachmentChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            labelColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun HoldToRecordButton(
    isRecording: Boolean,
    onPressStart: () -> Boolean,
    onPressEnd: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (isRecording) MeshAccent.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .pointerInput(isRecording) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val started = onPressStart()
                        waitForUpOrCancellation()
                        if (started) {
                            onPressEnd()
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Mic,
                contentDescription = "Hold to record",
                tint = if (isRecording) MeshAccent else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CallControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = CircleShape,
            color = when {
                danger -> Color(0xFFD64545)
                active -> MeshAccent.copy(alpha = 0.22f)
                else -> MaterialTheme.colorScheme.surface
            }
        ) {
            IconButton(onClick = onClick, modifier = Modifier.size(58.dp)) {
                Icon(icon, contentDescription = label, tint = if (danger) Color.White else MaterialTheme.colorScheme.onSurface)
            }
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MeshField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    isPassword: Boolean = false,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(leadingIcon, contentDescription = null) },
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = KeyboardType.Text,
            capitalization = capitalization
        ),
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun FilledActionButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (enabled) MeshAccent else MeshWarning.copy(alpha = 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(vertical = 16.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Composable
private fun AvatarCircle(label: String, imageUri: String? = null, size: Dp = 44.dp) {
    if (!imageUri.isNullOrBlank()) {
        AsyncImage(
            model = imageUri,
            contentDescription = label,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .background(MeshAccentGradient, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label.trim().take(1).uppercase(Locale.getDefault()),
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.34f).sp
            )
        }
    }
}

@Composable
private fun MetricPill(title: String, value: String) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
}

@Composable
private fun DayDivider(timestamp: Long) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                text = SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date(timestamp)),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun resolvePickedAsset(context: Context, uri: Uri): PickedAsset? {
    val resolver = context.contentResolver
    var name = "attachment"
    var size = 0L
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
            if (sizeIndex >= 0) size = cursor.getLong(sizeIndex)
        }
    }
    return PickedAsset(uri = uri.toString(), name = name, size = size)
}

private fun readLastKnownLocation(context: Context): SharedLocation? {
    val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fineGranted && !coarseGranted) return null

    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = manager.getProviders(true)
    var best: Location? = null
    providers.forEach { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()?.let { location ->
            val currentBest = best
            if (currentBest == null || location.time > currentBest.time) best = location
        }
    }
    return best?.let {
        SharedLocation(
            latitude = it.latitude,
            longitude = it.longitude,
            label = "Current device location"
        )
    }
}

private suspend fun sendMessageToReachablePeers(
    context: Context,
    transport: BlufiLocalTransport,
    sender: User,
    target: ThreadTarget,
    contacts: List<Contact>,
    message: Message
): Boolean {
    val recipients = deliveryContacts(target, contacts)
        .distinctBy { it.userId }
    if (recipients.isEmpty()) return false

    var delivered = false
    recipients.forEach { contact ->
        val wireMessage = message.toWireMessage(
            context = context,
            sender = sender,
            target = target,
            recipient = contact,
            senderPort = transport.currentEndpoint()?.port ?: BlufiLocalTransport.TCP_PORT
        )
        val tcpDelivered = contact.endpointCandidates().any { host ->
            transport.sendMessage(host, contact.endpointPort.takeIf { it > 0 } ?: BlufiLocalTransport.TCP_PORT, wireMessage)
        }
        val bluetoothDelivered = if (tcpDelivered) {
            false
        } else {
            val specificAddress = contact.bluetoothAddress
            when {
                !specificAddress.isNullOrBlank() -> {
                    val messageForSpecificDevice = if (contact.userId == deriveUserIdFromBluetoothAddress(specificAddress)) {
                        wireMessage.copy(recipientId = null)
                    } else {
                        wireMessage
                    }
                    transport.sendBluetoothMessage(specificAddress, messageForSpecificDevice)
                }

                target is ThreadTarget.Direct -> transport.sendBluetoothToBondedDevices(wireMessage)
                else -> false
            }
        }
        delivered = delivered || tcpDelivered || bluetoothDelivered
    }
    return delivered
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

private fun deliveryContacts(target: ThreadTarget, contacts: List<Contact>): List<Contact> {
    return when (target) {
        is ThreadTarget.Direct -> listOf(
            contacts.firstOrNull { it.id == target.contact.id || it.userId == target.contact.userId } ?: target.contact
        )

        is ThreadTarget.GroupThread -> target.group.memberIds.mapNotNull { memberId ->
            contacts.firstOrNull { it.id == memberId }
        }
    }
}

private suspend fun Message.toWireMessage(
    context: Context,
    sender: User,
    target: ThreadTarget,
    recipient: Contact,
    senderPort: Int
): BlufiWireMessage {
    val mediaPayload = withContext(Dispatchers.IO) { readMediaPayload(context, this@toWireMessage) }
    return BlufiWireMessage(
        id = id,
        senderId = sender.userId,
        senderName = sender.name,
        recipientId = recipient.userId.takeUnless { target.isGroup },
        senderPort = senderPort,
        threadId = target.id.takeIf { target.isGroup },
        threadName = target.title.takeIf { target.isGroup },
        isGroupMessage = target.isGroup,
        text = text,
        timestamp = timestamp,
        messageType = type,
        mediaName = mediaName,
        mediaSize = mediaSize,
        mediaMime = mediaPayload?.mimeType,
        mediaBytesBase64 = mediaPayload?.bytesBase64,
        latitude = latitude,
        longitude = longitude,
        locationLabel = locationLabel,
        pollOptions = pollOptions
    )
}

private data class MediaPayload(
    val mimeType: String?,
    val bytesBase64: String
)

private fun readMediaPayload(context: Context, message: Message): MediaPayload? {
    val uri = message.mediaUrl?.takeIf { it.isNotBlank() } ?: return null
    if (message.type !in setOf("image", "file", "mp3", "voice")) return null
    if (message.mediaSize > MAX_INLINE_MEDIA_BYTES) return null

    return runCatching {
        val parsed = Uri.parse(uri)
        val bytes = context.contentResolver.openInputStream(parsed)?.use { it.readBytes() } ?: return@runCatching null
        if (bytes.size.toLong() > MAX_INLINE_MEDIA_BYTES) return@runCatching null
        MediaPayload(
            mimeType = context.contentResolver.getType(parsed),
            bytesBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        )
    }.getOrNull()
}

private const val MAX_INLINE_MEDIA_BYTES = 8 * 1024 * 1024L

private fun generateBlufiId(name: String, seed: String): String {
    val compact = name.filter { it.isLetterOrDigit() }.uppercase(Locale.getDefault())
    val suffix = (compact + seed.uppercase(Locale.getDefault()) + "BLUFI0000").takeLast(5)
    return "BLU-$suffix"
}

private fun deriveUserIdFromPeer(peer: NearbyPeer): String {
    return deriveUserIdFromBluetoothAddress(peer.address)
}

private fun deriveUserIdFromBluetoothAddress(address: String): String {
    val cleanAddress = address.filter { it.isLetterOrDigit() }.uppercase(Locale.getDefault())
    return "BLU-${cleanAddress.takeLast(5).padStart(5, '0')}"
}

private fun NearbyPeer.toPendingContact(): PendingReaderContact {
    val isBluetooth = transportLabel.contains("Bluetooth", ignoreCase = true)
    return PendingReaderContact(
        sourceName = displayName,
        suggestedName = displayName,
        userId = deriveUserIdFromPeer(this),
        transportLabel = transportLabel,
        isNearby = true,
        bluetoothAddress = address.takeIf { isBluetooth }
    )
}

private fun BlufiRemotePeer.toPendingContact(): PendingReaderContact {
    return PendingReaderContact(
        sourceName = name,
        suggestedName = name,
        userId = userId,
        transportLabel = transportLabel,
        isNearby = true,
        endpointHost = host,
        endpointPort = port,
        endpointHosts = listOf(host),
        publicKey = publicKey
    )
}

private fun BlufiQrContact.toPendingContact(): PendingReaderContact {
    return PendingReaderContact(
        sourceName = name,
        suggestedName = name,
        userId = userId,
        transportLabel = if (!endpointHost.isNullOrBlank()) "Wi-Fi Direct" else "QR code",
        isNearby = !endpointHost.isNullOrBlank(),
        endpointHost = endpointHost,
        endpointPort = endpointPort,
        endpointHosts = endpointHosts,
        publicKey = publicKey
    )
}

private fun RecordedVoiceNote.toVoiceMessage(
    chatId: String,
    senderId: String,
    senderName: String
): Message {
    return Message(
        id = UUID.randomUUID().toString(),
        chatId = chatId,
        senderId = senderId,
        senderName = senderName,
        text = "Voice note",
        timestamp = System.currentTimeMillis(),
        status = MessageStatus.SENT,
        isMine = true,
        type = "voice",
        mediaUrl = uriString,
        mediaName = fileName,
        mediaSize = fileSize
    )
}

private fun formatDuration(seconds: Int): String {
    val minutes = seconds / 60
    val remain = seconds % 60
    return String.format(Locale.getDefault(), "%d:%02d", minutes, remain)
}

private fun formatVoiceSize(bytes: Long): String {
    val seconds = (bytes / 2500L).coerceAtLeast(5L).toInt()
    return formatDuration(seconds)
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Saved locally"
    val kb = bytes / 1024f
    return if (kb < 1024f) {
        String.format(Locale.getDefault(), "%.0f KB", kb)
    } else {
        String.format(Locale.getDefault(), "%.1f MB", kb / 1024f)
    }
}

private fun Double?.formatCoord(): String {
    if (this == null) return "--"
    return String.format(Locale.getDefault(), "%.5f", this)
}

private fun readAudioDurationMs(context: Context, uriString: String?): Long? {
    if (uriString.isNullOrBlank()) return null
    val retriever = MediaMetadataRetriever()
    return runCatching {
        retriever.setDataSource(context, Uri.parse(uriString))
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
    }.getOrNull().also {
        runCatching { retriever.release() }
    }
}

private fun Long.toShortTime(): String = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(this))

private fun sameDay(first: Long, second: Long): Boolean {
    val formatter = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    return formatter.format(Date(first)) == formatter.format(Date(second))
}
