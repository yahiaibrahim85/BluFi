# 📡 blufi — Mesh Secure

![License](https://img.shields.io/badge/License-MIT-2563EB.svg)
![Platform](https://img.shields.io/badge/Platform-Android%20API%2026%2B-16A34A.svg)
![Transport](https://img.shields.io/badge/Transport-Wi--Fi%20Direct%20%7C%20Bluetooth%20Classic-F97316.svg)
![Security](https://img.shields.io/badge/Identity-ECDSA%20(Android%20Keystore)-DC2626.svg)
![Status](https://img.shields.io/badge/Status-Research%20%2F%20Prototype-F59E0B.svg)

**Decentralized • Local-First • Infrastructure-Independent • Peer-to-Peer**

---

## About

**blufi** is an Android messaging app and research project that works completely offline — no internet connection, no cloud backend, and no central server at any point. Two or more Android phones near each other connect directly over **Wi-Fi Direct** (with **Bluetooth Classic** as a fallback), discover one another, and exchange messages, images, files, voice notes, locations, and polls straight from device to device.

Every device generates its own cryptographic identity on-device (an ECDSA keypair stored in the Android Keystore), so every message can be signed by its sender and verified by its recipient — meaning a receiving device can always confirm a message genuinely came from the device it claims to be from, and wasn't altered along the way. Data is stored locally in an on-device SQLite database, and devices acting as a Wi-Fi Direct group owner can relay messages a few hops further to reach devices that aren't directly connected.

The longer-term goal, documented throughout this README, is to grow this into a full secure mesh communication protocol — adding end-to-end payload encryption, proper multi-hop routing, and a BLE-based low-power discovery layer on top of what already runs today.

---

## A note on how to read this document

This README documents **two different things side by side**, and keeps them clearly labeled so neither gets confused for the other:

- **✅ Implemented** — verified directly against the current source code (`com.example.blufi`). If it's marked this way, it runs today.
- **🧭 Roadmap / Vision** — part of the protocol's intended long-term design, described here for direction and context, but **not yet in the code**.

Earlier drafts of protocol documentation for this project described a fuller security stack (BLE discovery, ECDH key exchange, AES-256-GCM payload encryption). That is the direction the project is headed, and it's kept here as the architectural vision — but it is important to state plainly: **the current implementation does not yet include BLE, ECDH, or payload encryption.** The sections below show exactly where the line is.

---

## 1. Abstract

blufi is a decentralized communication protocol and Android reference implementation for peer-to-peer communication in environments where traditional network infrastructure is unavailable, unreliable, or intentionally avoided. Instead of depending on cellular networks, the public internet, or a permanent central server, participating devices form a local, dynamic communication fabric using the wireless radios already on the phone.

## 2. The Challenge

Design and build a communication system that works entirely offline — no internet, no cloud, no central servers — for secure local messaging between nearby devices.

## 3. Design Goals

| Goal | Status today |
|---|---|
| **Decentralization** — no server or internet required | ✅ Implemented |
| **Infrastructure independence** — useful with zero connectivity | ✅ Implemented |
| **Peer authenticity** — every message provably comes from who it says | ✅ Implemented (ECDSA signing) |
| **Multi-hop reachability** — messages can travel through intermediate devices | 🧭 Partial (single-hop relay via Wi-Fi Direct group owner only, capped at 3 hops) |
| **Payload confidentiality** — message contents unreadable in transit | 🧭 Roadmap (not yet implemented — see §7) |
| **Transport separation** — discovery and data on independent radios | 🧭 Roadmap (currently both run over Wi-Fi Direct / Bluetooth Classic; BLE control plane not yet added) |

## 4. Non-Goals

blufi does not claim perfect anonymity, guaranteed delivery, or protection against a compromised endpoint device. It focuses specifically on local decentralized communication, peer-to-peer sessions, basic relay, and infrastructure-independent operation. Full security and privacy guarantees depend on the protocol work described in the roadmap.

---

## 5. What's actually running today (verified against source)

| Layer | What's implemented |
|---|---|
| **Identity** | On-device profile with an auto-generated `BLU-XXXXX` ID. No accounts, no registration server. |
| **Device identity / crypto** | A hardware-backed **ECDSA (secp256r1)** keypair is generated per device inside the **Android Keystore**. Every outgoing message is signed (`SHA256withECDSA`); every incoming message's signature and payload hash are verified before it's accepted. |
| **Discovery** | Android `WifiP2pManager` for Wi-Fi Direct peer/group discovery, plus a UDP broadcast beacon on the resulting local subnet; Bluetooth Classic device scan as a fallback path. |
| **Data transport** | A TCP socket server/client for messages, a separate TCP channel for larger binary attachments, and Bluetooth Classic **RFCOMM** sockets when Wi-Fi Direct isn't available. |
| **Relay** | When a device is the Wi-Fi Direct group owner, it forwards messages toward peers it's connected to, up to a hop cap (`MAX_HOPS = 3`). This is a first step toward multi-hop mesh, not a full ad-hoc routing engine yet. |
| **Contact exchange** | A QR code encoding a `blufi://contact` URI with name, ID, public key, and reachable endpoints — scan-to-pair, no typing. |
| **Storage** | Room/SQLite database (schema v7, three real migrations already written) for users, contacts, messages, groups, and call logs — fully local, no cloud sync. |
| **Messaging features** | Text, images, files, MP3, voice notes (record & playback), location sharing, polls, group chats, delivery/seen status, unread counts — wired end-to-end through the transport and database layers. |
| **UI** | Full Jetpack Compose + Material 3 app: registration, chat list, group list, a "Reader" screen (QR + nearby discovery), settings, and a call screen. |

### Partially implemented

- **Voice calls**: the call screen UI (mute, speaker, live duration, call-log entry) is complete, but there is no real-time audio streaming path yet (no `AudioRecord`/`AudioTrack` over the mesh). Today it's a UI/state simulation, not a working call.
- **Mesh relay**: works through the Wi-Fi Direct group owner only, with a hop cap — not yet a general ad-hoc mesh across many independently-connected devices.

### Not implemented yet

- **Payload encryption.** Messages are currently **signed, not encrypted** — integrity and sender authenticity are verified, but message contents are sent as plain JSON over the socket. Confidentiality (ECDH session keys + AES-256-GCM, described in the vision below) is a roadmap item, not a shipped feature.
- **At-rest database encryption.** The local Room/SQLite file is not currently encrypted on disk.
- **BLE control plane.** Discovery/control currently rides on Wi-Fi Direct + Bluetooth Classic; a dedicated low-power BLE discovery layer is part of the future architecture, not the current one.
- Automated tests and CI/CD.

**Honest completion estimate:** the core offline messaging + P2P transport + device-identity layer is roughly **65–75% of a working MVP**. The security architecture described from §7 onward is the intended direction for the protocol, and is what separates the current prototype from the "secure mesh protocol" vision.

---

## 6. System Architecture

```
┌─────────────────────────────────────────┐
│            APPLICATION LAYER             │   ✅ Implemented
│  Messaging • Files • Media • Polls       │
├─────────────────────────────────────────┤
│              SECURITY LAYER              │   🔶 Partial — identity/signing only
│  ECDSA Identity • Sign/Verify • SHA-256  │
├─────────────────────────────────────────┤
│              SESSION LAYER               │   🧭 Roadmap — no formal handshake yet
│  Handshake • State • Key Lifecycle       │
├─────────────────────────────────────────┤
│               MESH LAYER                 │   🔶 Partial — GO relay, hop cap only
│  Routing • Forwarding • TTL • Dedup      │
├─────────────────────────────────────────┤
│             TRANSPORT LAYER              │   ✅ Implemented
│  Wi-Fi Direct (TCP/UDP) • Bluetooth RFCOMM│
├─────────────────────────────────────────┤
│                 DEVICE                   │
│           Android Wireless Stack         │
└─────────────────────────────────────────┘
```

---

## 7. Security Architecture — current vs. vision

### ✅ Implemented today

```
Device Boot
    │
    ▼
Generate/Load ECDSA Keypair (Android Keystore, secp256r1)
    │
    ▼
Sign outgoing message  ──────►  SHA256withECDSA signature attached
    │
    ▼
Peer receives message
    │
    ▼
Verify signature + payload hash  ──► accept / reject
```

This gives **authenticity and integrity**: a receiver can be confident a message came from the claimed device and wasn't altered in transit. It does **not** currently give confidentiality — anyone able to observe the local network traffic can read message contents, since there is no encryption step.

### 🧭 Roadmap — the intended full security stack

```
┌────────────────────────────────────┐
│         Identity / Trust            │   ✅ have this (ECDSA identity)
├────────────────────────────────────┤
│         Key Agreement (ECDH)        │   🧭 not yet implemented
├────────────────────────────────────┤
│     Key Derivation (HKDF / KDF)     │   🧭 not yet implemented
├────────────────────────────────────┤
│  Authenticated Encryption (AES-256-GCM) │ 🧭 not yet implemented
├────────────────────────────────────┤
│   Replay / Freshness (seq + nonce)  │   🧭 not yet implemented
└────────────────────────────────────┘
```

Closing this gap — ephemeral ECDH per session, HKDF-derived session keys, and AES-256-GCM authenticated encryption of the payload — is the highest-value next step for turning this from "signed" into genuinely "secure."

---

## 8. Mesh Networking Model (vision)

```
Node A ─── Node B ─── Node C
              │
              └──── Node D
```

Today, relay only happens **through a Wi-Fi Direct group owner**, capped at 3 hops. The longer-term model — general multi-hop forwarding between any set of neighboring devices, with proper route discovery and recovery when a path disappears — is not yet built:

```
CONNECTED
    │ connection failure
    ▼
RECOVERY
    │
    ├── route available ──► CONNECTED
    └── no route ──────────► DISCOVERY
```

---

## 9. Threat Model

| Attacker | Current defense | Gap |
|---|---|---|
| **Passive eavesdropper** | None yet | No payload encryption — traffic is readable if observed |
| **Active attacker (injection/tamper)** | ECDSA signature + hash verification | Solid for tamper detection today |
| **Replay attacker** | None yet | No sequence numbers / nonces / freshness tracking |
| **Malicious relay** | None yet | Relay node currently sees plaintext; end-to-end encryption would fix this |
| **Compromised endpoint** | Out of scope | Cryptography can't compensate for a compromised device |

---

## 10. Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3
- **Persistence:** Room (SQLite), Jetpack DataStore (settings)
- **Concurrency:** Kotlin Coroutines & Flow
- **Networking:** Raw `java.net` TCP/UDP sockets over Wi-Fi Direct, Bluetooth Classic RFCOMM
- **Security:** Android Keystore, ECDSA (secp256r1), SHA-256
- **Media/QR:** Coil (image loading), ZXing + `journeyapps` barcode scanner
- **Build:** Gradle 8.2, Android Gradle Plugin 8.2.0, Kotlin 1.9.22

---

## 11. Package Structure

```
com.example.blufi
├── MainActivity.kt           # App entry point + full Compose UI
├── data/
│   ├── database/               # Room entities, DAOs, migrations
│   ├── datasource/              # DataStore-backed settings
│   └── repository/              # MeshRepository — single source of truth
├── nearby/                    # Wi-Fi Direct + Bluetooth discovery manager
├── transport/                  # TCP/UDP/Bluetooth transport, crypto, sync engine
├── qr/                         # QR contact-card encode/decode
├── voice/                      # Voice note recording/playback
└── ui/theme/                   # Compose theme, colors, typography
```

---

## 12. Getting Started

```bash
git clone <this-repo>
cd MeshSecureFinal
./gradlew assembleDebug
```

Install the APK on **two or more Android devices** — Wi-Fi Direct and Bluetooth P2P can't be meaningfully tested on a single emulator — and grant the requested permissions on first launch.

Location, Wi-Fi state, and Bluetooth permissions are required by Android itself to perform Wi-Fi Direct and Bluetooth discovery; they are not used for tracking, and no location data leaves the device unless explicitly shared inside a chat.

---

## 13. Development Roadmap

**Phase I — Foundation** ✅
- [x] System concept & architecture
- [x] Wi-Fi Direct + Bluetooth Classic transport
- [x] Device identity (ECDSA) and message signing
- [x] Local Room/SQLite storage
- [x] Full messaging UI (text, media, voice, location, polls, groups)
- [x] QR-based contact exchange
- [x] Hop-limited relay via Wi-Fi Direct group owner

**Phase II — Protocol Core** 🧭
- [ ] Formal versioned packet specification
- [ ] ECDH session key agreement
- [ ] HKDF-based session key derivation
- [ ] AES-256-GCM payload encryption
- [ ] Replay protection (sequence numbers / nonces)
- [ ] General multi-hop routing engine (beyond group-owner relay)

**Phase III — Application Layer**
- [ ] Real-time voice call audio transport
- [ ] Chunked large-file transfer with resume
- [ ] Network topology visualization

**Phase IV — Security Hardening**
- [ ] At-rest database encryption
- [ ] Formal threat model review
- [ ] Automated + adversarial testing
- [ ] Independent security review

**Phase V — Advanced Networking**
- [ ] BLE control plane for lower-power discovery
- [ ] Trust-aware / congestion-aware routing
- [ ] Privacy-preserving discovery

---

## 14. Potential Applications

Emergency and disaster-response communication, off-grid or remote team coordination, temporary event networks, and field operations where conventional infrastructure is unavailable or untrusted — plus general education and research into wireless mesh networking, distributed systems, and mobile cryptography.

---

## 15. Project Status

blufi is an active research and development project. The sections above are written to make a clear distinction between **what runs today** and **the protocol direction the project is working toward** — please don't read any 🧭 Roadmap item as a shipped feature. Security-critical components, even the ones implemented, should be considered experimental until independently reviewed.

## 16. License

Released under the MIT License. See `LICENSE` for the full text.

## 17. Disclaimer

This is a research/learning project exploring offline peer-to-peer messaging architecture on Android. It has not undergone a security audit and, in its current state, should not be relied on for confidential or safety-critical communication — message contents are currently authenticated but not encrypted in transit.

---

**Built for resilient communication at the edge.**
