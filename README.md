# BudsPro 🎧✨

[![Kotlin Version](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin)](https://kotlinlang.org)
[![Android SDK](https://img.shields.io/badge/API-26%20--%2036-3DDC84?style=flat-square&logo=android)](https://developer.android.com)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2F%20Material%203-4285F4?style=flat-square&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg?style=flat-square)](LICENSE)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](https://github.com/danish019ah/BudsPro/pulls)

**BudsPro** is an open-source, ultra-lightweight, privacy-focused Android companion application designed for real-time per-bud battery monitoring, Active Noise Cancellation (ANC) management, hardware equalizer profiles, touch gesture remapping, acoustic locator chirp ("Find My Earbuds"), and customizable floating frosted glass popups for wireless earbuds, headphones, and Bluetooth audio equipment.

Engineered natively with **Kotlin**, **Jetpack Compose (Material 3)**, **Coroutines**, and low-level **Bluetooth RFCOMM Vendor Sockets**, BudsPro provides a unified, cross-brand experience for devices including **Realme Buds**, **OnePlus Buds**, **OPPO Enco**, **Apple AirPods**, **Samsung Galaxy Buds**, **Soundpeats**, **Sony WF/WH series**, **Anker Soundcore**, and generic Bluetooth headsets.

---

## 📱 Screenshots & Preview

Explore the BudsPro interface and its key features.

<table>
  <tr>
    <td align="center"><img src="Demo/1.jpeg" width="100%" alt="BudsPro Preview 1"/></td>
    <td align="center"><img src="Demo/2.jpeg" width="100%" alt="BudsPro Preview 2"/></td>
  </tr>
  <tr>
    <td align="center"><img src="Demo/3.jpeg" width="100%" alt="BudsPro Preview 3"/></td>
    <td align="center"><img src="Demo/4.jpeg" width="100%" alt="BudsPro Preview 4"/></td>
  </tr>
</table>

---

## 📖 Table of Contents

- [🌟 Why BudsPro? (Pros & Advantages)](#-why-budspro-pros--advantages)
- [✨ Feature Deep Dive](#-feature-deep-dive)
  - [1. Header Acoustic Locator ("Find My Earbuds")](#1-header-acoustic-locator-find-my-earbuds)
  - [2. Multi-Source Battery Telemetry Engine](#2-multi-source-battery-telemetry-engine)
  - [3. Active Noise Cancellation (ANC) Studio](#3-active-noise-cancellation-anc-studio)
  - [4. Sound & Touch Studio (Extended Controls)](#4-sound--touch-studio-extended-controls)
  - [5. Floating Glass Popup & Customization Studio](#5-floating-glass-popup--customization-studio)
  - [6. Spatial Glass Design System](#6-spatial-glass-design-system)
- [🎧 Hardware & Device Compatibility Matrix](#-hardware--device-compatibility-matrix)
- [🏗️ Architecture & System Flow](#️-architecture--system-flow)
- [📡 RFCOMM Binary Protocol Specification](#-rfcomm-binary-protocol-specification)
- [🛠️ Getting Started & Build Guide](#️-getting-started--build-guide)
- [🔐 Permissions & Security Audit](#-permissions--security-audit)
- [🤝 Contributing & Community](#-contributing--community)
- [📜 License](#-license)

---

## 🌟 Why BudsPro? (Pros & Advantages)

| Advantage | BudsPro | OEM Apps (Realme Link / HeyMelody / Wearable) |
| :--- | :---: | :---: |
| **Privacy & Telemetry** | 🛡️ **100% Offline & Zero Analytics** | ❌ Mandates cloud accounts, location, & analytics |
| **App Size & Memory** | ⚡ **~5 MB Lightweight APK** | ❌ 100MB–300MB heavyweight bloatware |
| **Multi-Brand Support** | 🎧 **Unified Control for All Earbuds** | ❌ Locked to specific brand ecosystem |
| **UI Aesthetics** | 💎 **Material 3 Minimal design** | ❌ Generic legacy UI layouts |
| **Custom Popups** | 🪟 **Live Dimension & Corner Adjustment** | ❌ Rigid non-customizable popup cards |
| **Open Source** | 🔓 **Apache 2.0 Open Source** | ❌ Proprietary closed-source binaries |

---

## ✨ Feature Deep Dive

### 1. Header Acoustic Locator ("Find My Earbuds")
- **Top-Header Location Action**: Access locator chirps directly from the top-right header button (`Icons.Rounded.LocationOn`).
- **Active Ringing Indication**: Button icon dynamically illuminates red (`tokens.dangerRed`) when locator chirps are actively playing.
- **Acoustic Sine Wave Generator**: Generates alternating **3550 Hz** and **4150 Hz** high-frequency sine wave chirps at 44.1 kHz 16-bit PCM.
- **Audio Stream Routing**: Automatically overrides `STREAM_MUSIC` volume to maximum and forces output directly to connected Bluetooth audio endpoints (`AudioDeviceInfo.TYPE_BLUETOOTH_A2DP`, `TYPE_BLE_HEADSET`).

### 2. Multi-Source Battery Telemetry Engine
- **Per-Bud Breakdown**: Real-time independent telemetry for **Left Earbud**, **Right Earbud**, and **Charging Case**.
- **Single-Earbud Logic**: Detects when one earbud is placed into the case, maintaining active telemetry for the remaining in-ear bud without falling back to stale data.
- **4-Layer Telemetry Fallback Engine**:
  1. **Layer 1 (RFCOMM Sockets)**: Direct binary packet decoding over HeyTap (`0000079A-D102-11E1-9B23-00025B00A5A5`) & SPP UUIDs.
  2. **Layer 2 (Untethered OS Metadata)**: Reads native Android system metadata (`METADATA_UNTETHERED_LEFT_BATTERY`, `RIGHT_BATTERY`, `CASE_BATTERY`).
  3. **Layer 3 (Google Fast Pair)**: Reactive TTL cache repository parsing Fast Pair BLE broadcast packets.
  4. **Layer 4 (HFP AT Commands)**: Parses vendor `IPHONEACCEV` AT commands for standard headsets.

### 3. Active Noise Cancellation (ANC) Studio
- Instant acoustic environment switching with low-latency binary command dispatch:
  - **ANC High / Smart**: Maximum acoustic noise isolation.
  - **Transparency Mode**: Ambient sound pass-through for environmental awareness.
  - **Normal / Off**: Standard passive noise isolation.

### 4. Sound & Touch Studio (Extended Controls)
- **Hardware Equalizer Profiles**: On-the-fly switching between hardware DSP profiles:
  - *Recommended / Balanced*
  - *Clear Vocals*
  - *Nature Balance*
  - *Clear Bass / Bass Boost*
- **Hardware Audio Enhancements**:
  - **Low Latency (Game Mode)**: Ultra-low latency processing for video and gaming sync.
  - **Wind Noise Reduction**: Suppresses outdoor wind rush on dual-microphone hardware.
  - **Volume Enhancer**: Boosts overall output for quiet recordings.
  - **3D Spatial Audio**: Expands acoustic soundstage processing.
  - **Dynamic Emerald Highlights**: Feature icons illuminate with emerald green highlights (`tokens.accentEmeraldHighlight`) when enabled.
- **Touch Gesture Remapping**: Rebind touch sensors independently for **Left** and **Right** earbuds across 6 gesture triggers:
  - *Left Double Tap* & *Right Double Tap*
  - *Left Triple Tap* & *Right Triple Tap*
  - *Left Long Press / Hold* & *Right Long Press / Hold*
  - **Supported Actions**: *Play/Pause*, *Next Track*, *Previous Track*, *Voice Assistant (Google Assistant)*, *ANC Mode Toggle*, *Game Mode Toggle*, *Volume Up*, *Volume Down*.
- **Dual Connection Status**: Displays multi-point audio connection state.

### 5. Floating Glass Popup & Customization Studio
- System overlay window (`TYPE_APPLICATION_OVERLAY`) that triggers automatically when earbuds connect.
- **Appearance Studio**: Customize popup dimensions live using real-time sliders:
  - **Popup Width**: Adjustable from **70% to 96%** screen width.
  - **Popup Height**: Adjustable from **190 dp to 340 dp**.
  - **Corner Radius**: Adjustable from **12 dp to 42 dp**.
- **Dark Recessed Close ('X') Buttons**: Clean, frosted glass close controls matching active device well styling.

### 6. Spatial Glass Design System
- **AMOLED Dark Mode**: Deep obsidian black (`#000000` / `#09090B`) theme with specular glass highlights.
- **Platinum Slate Light Mode**: High-contrast light mode with clean borders.
- **Hardware Blur Engine**: Android 12+ (API 31+) native `RenderEffect` background blur and `WindowManager.LayoutParams.FLAG_BLUR_BEHIND` modal blur.

---

## 🎧 Hardware & Device Compatibility Matrix

| Brand / Model Series | Battery Telemetry | ANC Control | EQ Profiles | Touch Gestures | Game Mode | Locator Chirp | Protocol Used |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **Realme Buds** (T310, T110, Air 5, Air 6, Wireless 3) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | HeyTap RFCOMM |
| **OnePlus Buds** (Buds 3, Buds Pro 2, Z2, Nord Buds) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | HeyTap RFCOMM |
| **OPPO Enco** (Air 3, X2, Free 2) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | HeyTap RFCOMM |
| **Apple AirPods** (Series 2, 3, Pro, Max) | ✅ | ⚙️ OS | — | — | — | ✅ | OS Metadata / HFP |
| **Samsung Galaxy Buds** (Live, Pro, 2, FE) | ✅ | ⚙️ OS | — | — | — | ✅ | OS Metadata / FastPair |
| **Soundpeats / QCY / Anker / Sony** | ✅ | — | — | — | — | ✅ | FastPair / HFP |
| **Generic Bluetooth Audio Equipment** | ✅ | — | — | — | — | ✅ | Standard HFP / A2DP |

---

## 🏗️ Architecture & System Flow

```mermaid
graph TD
    A[Bluetooth ACL Connection Event] --> B[EarbudRfcommController]
    B --> C{Vendor Protocol Match?}
    C -- HeyTap / RFCOMM --> D[RFCOMM Binary Socket Handshake]
    C -- Untethered Metadata --> E[Android BluetoothMetadata API]
    C -- Fast Pair BLE --> F[FastPairBatteryRepository]
    D --> G[Parse Left, Right, Case Battery Telemetry]
    E --> G
    F --> G
    G --> H[LiveBudsTelemetry StateFlow]
    H --> I[MainScreen Jetpack Compose UI]
    H --> J[PopupOverlayManager Floating Glass Sheet]
```

---

## 📡 RFCOMM Binary Protocol Specification

BudsPro communicates directly with HeyTap-compatible hardware via RFCOMM sockets using UUID `0000079A-D102-11E1-9B23-00025B00A5A5`.

### Hex Packet Framing Format
```text
+----------+----------+------------+------------+-----------+-----------+----------+---------------+
| Header   | Length   | Reserved   | Reserved   | CmdGroup  | CmdID     | SubID    | Payload Data  |
| 1 Byte   | 1 Byte   | 2 Bytes    | 1 Byte     | 1 Byte    | 1 Byte    | 1 Byte   | N Bytes       |
| 0xAA     | 0x07+N   | 0x00 0x00  | 0x00       | Group ID  | Command   | Sub ID   | Value / Tags  |
+----------+----------+------------+------------+-----------+-----------+----------+---------------+
```

### Protocol Opcode Reference Table
| Function | Binary Command Sequence |
| :--- | :--- |
| **Handshake Sequence** | `AA 07 00 00 00 01 01 00 00` |
| **Query Battery Status** | `AA 07 00 00 06 01 F0 00 00` |
| **Set ANC Mode** | `AA 0B 00 00 0C 02 04 05 00 03 01 00 01 <MODE>` (`0x01` ANC, `0x02` Transparency, `0x03` Off) |
| **Set Low Latency (Game Mode)** | `AA 0B 00 00 04 02 04 05 00 01 01 00 01 <0x01/0x00>` |
| **Set Equalizer Preset** | `AA 0B 00 00 0C 02 04 05 00 07 01 00 01 <PRESET_ID>` |
| **Set Wind Noise Reduction** | `AA 0B 00 00 0C 02 04 05 00 0D 01 00 01 <0x01/0x00>` |

---

## 🛠️ Getting Started & Build Guide

### Prerequisites
- **Android Studio**: Ladybug (2024.2+) or later
- **JDK**: Java 17
- **Target SDK**: Android 15 (API 35) / Android 16 (API 36)
- **Minimum SDK**: Android 8.0 (API 26)

### Building from Source

```bash
# 1. Clone repository
git clone https://github.com/danish019ah/BudsPro.git

# 2. Change to project directory
cd BudsPro

# 3. Build Debug APK
./gradlew assembleDebug

# 4. Build Release APK
./gradlew assembleRelease
```

Output APK path: `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## 🔐 Permissions & Security Audit

- **`BLUETOOTH_CONNECT`**: Required on Android 12+ to detect connected audio devices and initiate binary RFCOMM socket channels.
- **`SYSTEM_ALERT_WINDOW`** (*Display Over Other Apps*): Required to render the floating glass connection sheet over other apps.
- **`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`**: Ensures background service responsiveness when earbuds connect while the screen is off.
- **`FOREGROUND_SERVICE_CONNECTED_DEVICE`**: Keeps background Bluetooth telemetry monitoring active without OS process termination.

---

## 🤝 Contributing & Community

Contributions are welcome! If you would like to support new earbud vendor protocols, improve UI animations, or fix bugs:

1. **Fork** the repository.
2. Create a feature branch (`git checkout -b feature/new-protocol`).
3. Commit your changes (`git commit -m 'Add support for new earbud model'`).
4. Push to the branch (`git push origin feature/new-protocol`).
5. Open a **Pull Request**.

---

## 📜 License

```text
Copyright 2025 Danish Yousuf

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
