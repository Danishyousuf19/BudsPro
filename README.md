# BudsPro 🎧✨

[![Kotlin Version](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin)](https://kotlinlang.org)
[![Android SDK](https://img.shields.io/badge/API-26%20--%2036-3DDC84?style=flat-square&logo=android)](https://developer.android.com)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2F%20Material%203-4285F4?style=flat-square&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg?style=flat-square)](LICENSE)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](https://github.com/danish019ah/BudsPro/pulls)

**BudsPro** is an open-source, high-performance Android application designed for real-time per-bud battery monitoring, Active Noise Cancellation (ANC) control, equalizer presets, touch gesture customization, acoustic locator chirp ("Find My Earbuds"), and floating glass popups for wireless earbuds, headphones, and Bluetooth audio equipment.

Engineered natively with **Kotlin**, **Jetpack Compose**, **Kotlin Coroutines**, and low-level **Bluetooth RFCOMM Vendor Sockets**, BudsPro provides a seamless experience for devices including **Realme Buds**, **OnePlus Buds**, **OPPO Enco**, **Apple AirPods**, **Samsung Galaxy Buds**, **Soundpeats**, **Sony WF/WH series**, **Anker Soundcore**, and generic Bluetooth headsets.

---

## 📖 Table of Contents

- [Features](#-features)
- [Hardware & Device Compatibility](#-hardware--device-compatibility)
- [Deep Dive Technical Architecture](#-deep-dive-technical-architecture)
- [RFCOMM Protocol Specification](#-rfcomm-protocol-specification)
- [Project Structure](#-project-structure)
- [Getting Started & Build Guide](#-getting-started--build-guide)
- [Permissions Explained](#-permissions-explained)
- [GitHub Search Optimization (Topics)](#-github-search-optimization-topics)
- [License](#-license)

---

## ✨ Features

### 🔋 1. Live Per-Earbud & Case Battery Telemetry
- **Individual Bud Telemetry**: Independent battery tracking for **Left Earbud**, **Right Earbud**, and **Charging Case**.
- **Single-Earbud Detection**: Automatically detects when one earbud is placed back in the charging case or turned off, displaying exact active telemetry without false fallbacks.
- **Multi-Source Battery Engine**: Queries data across three complementary channels:
  1. **RFCOMM Vendor Sockets**: Direct binary stream parsing over HeyTap (`0000079A-D102-11E1-9B23-00025B00A5A5`) and SPP (`00001101-0000-1000-8000-00805F9B34FB`) UUIDs.
  2. **Android Untethered Metadata API**: Reads native system metadata (`METADATA_UNTETHERED_LEFT_BATTERY`, `METADATA_UNTETHERED_RIGHT_BATTERY`, `METADATA_UNTETHERED_CASE_BATTERY`).
  3. **Google Fast Pair Broadcasts**: Reactive 30-second TTL cache repository for Fast Pair broadcasts.
  4. **HFP AT Command Reflection**: Parses `IPHONEACCEV` AT vendor commands for standard headsets.

### 🎛️ 2. Sound & Touch Studio (Extended Controls)
- **Equalizer Presets**: On-the-fly switching between hardware EQ profiles:
  - *Default / Balanced*
  - *Bass Boost / Clear Bass*
  - *Serenade / Vocal Enhancement*
  - *Clear Treble*
- **Touch Gesture Remapping**: Rebind touch controls for both **Left** and **Right** earbuds independently across 6 interaction slots:
  - Left Double Tap & Right Double Tap
  - Left Triple Tap & Right Triple Tap
  - Left Long-Press / Hold & Right Long-Press / Hold
  - **Assignable Actions**: *Play/Pause*, *Next Track*, *Previous Track*, *Voice Assistant (Google Assistant)*, *ANC Mode Toggle*, *Low Latency / Game Mode Toggle*, *Volume Up*, *Volume Down*.
- **Low Latency / Gaming Mode**: Toggles ultra-low audio latency processing (`FEATURE_LOW_LATENCY`) for gaming and video lipsync.
- **Wind Noise Reduction**: Suppresses outdoor wind rush on supported hardware (`FEATURE_WIND_NOISE_REDUCTION`).
- **3D Spatial Audio**: Enables spatial soundstage audio processing (`FEATURE_3D_AUDIO`).
- **Voice Enhancer**: Speech clarity enhancement flag for voice calls (`FEATURE_VOICE_ENHANCER`).
- **Hardware Bass Boost**: Direct hardware bass enhancement toggle (`FEATURE_BASS_BOOST`).
- **Dual Connection Status**: Displays multi-point audio connection state.

### 🔇 3. Active Noise Cancellation (ANC) Manager
- Instant acoustic environment switching:
  - **ANC High / Max / Smart**: Active noise cancellation modes.
  - **Transparency Mode**: Ambient sound pass-through.
  - **Normal / Off**: Standard passive isolation.

### 🔊 4. Acoustic Locator Chirp ("Find My Earbuds")
- High-pitched acoustic chirp generator (alternating **3550Hz** and **4150Hz** sine waves at 44.1kHz 16-bit PCM).
- Automatically overrides `STREAM_MUSIC` volume to maximum during locator playback.
- Directly targets preferred Bluetooth audio output endpoints (`TYPE_BLUETOOTH_A2DP`, `TYPE_BLE_HEADSET`, `TYPE_BLE_SPEAKER`).

### 🪟 5. Floating Glass Connection Overlay
- System `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY` floating window that triggers upon earbud connection.
- Features animated dynamic battery rings, smooth swipe-to-dismiss gestures, and live customization:
  - **Width Adjuster**: 70% to 96% screen width.
  - **Height Adjuster**: 190dp to 340dp height.
  - **Corner Radius**: 12dp to 42dp corner radius.
  - **Collapsible Accordion Settings**: Top-anchored expandable settings card preventing accidental touch drags during main screen scrolling.

### 🎨 6. Spatial Glass Design System
- **AMOLED Dark Mode**: Deep obsidian black (`#000000` / `#09090B`) theme with specular glass highlights.
- **Platinum Slate Light Mode**: High-contrast light mode with clean borders.
- **Hardware Blur**: Android 12+ (API 31+) native `RenderEffect` background blur and `WindowManager.LayoutParams.FLAG_BLUR_BEHIND` modal blur.
- **Tactile Ripple Animations**: Material 3 wave ripple interactions and 3D scale feedback.

---

## 🎧 Hardware & Device Compatibility

| Device Series | Battery Telemetry | ANC Control | EQ Presets | Touch Gestures | Game Mode | Acoustic Locator |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Realme Buds** (T310, T110, Air 5, Air 6, Wireless 3) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **OnePlus Buds** (Buds 3, Buds Pro 2, Z2, Nord Buds) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **OPPO Enco** (Air 3, X2, Free 2) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **Apple AirPods** (Pro, Pro 2, Max, Gen 2/3) | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ |
| **Samsung Galaxy Buds** (Buds 2, FE, Pro) | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ |
| **Sony WF/WH Series** (WF-1000XM4/XM5, WH-1000XM5) | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ |
| **Generic Bluetooth Headsets & Speakers** | ✅ (HFP) | ❌ | ❌ | ❌ | ❌ | ✅ |

---

## 🛠️ Deep Dive Technical Architecture

```
com.personal.budspro/
├── MainActivity.kt                      # Activity Host & Lifecycle Bindings
├── data/
│   ├── AudioDeviceClassifier.kt         # Regex & capability heuristic classifier (TWS / Headphones / Speaker)
│   ├── EarbudBatteryExtractor.kt        # OS metadata, HFP AT commands & reflection extractor
│   ├── FastPairBatteryRepository.kt     # Reactive 30s cache repository for Google Fast Pair
│   └── PopupSettings.kt                 # SharedPreference persistence repository
├── overlay/
│   └── PopupOverlayManager.kt           # WindowManager overlay window controller
├── service/
│   ├── BluetoothEventReceiver.kt        # Instant ACL connect/disconnect BroadcastReceiver
│   ├── BootCompletedReceiver.kt         # Auto-start service listener on system boot
│   ├── EarbudPresenceService.kt        # CompanionDeviceService background presence listener
│   ├── EarbudRfcommController.kt        # Low-level RFCOMM vendor socket, ANC, EQ, gesture & chirp engine
│   └── FastPairNotificationListener.kt  # NotificationListenerService battery parser
└── ui/
    ├── BudsHeroBatteryCard.kt           # Main hero card with animated dynamic battery rings
    ├── EarbudsPopupContent.kt           # Floating connection popup overlay layout
    ├── FindMyEarbudsModal.kt            # Acoustic chirp locator dialog
    ├── MainScreen.kt                    # Primary Jetpack Compose application screen
    ├── QuickBudsComponents.kt           # Shared UI components
    ├── SpatialGlassTheme.kt             # Spatial glass token system & native blur
    ├── T310ExtendedControlsCard.kt      # Sound & Touch Studio (EQ, Gestures, Low Latency)
    └── theme/                           # Color, Type, and Theme definitions
```

---

## 📡 RFCOMM Protocol Specification

BudsPro communicates directly with HeyTap-compatible hardware via RFCOMM sockets using UUID `0000079A-D102-11E1-9B23-00025B00A5A5`.

### Hex Packet Structure
Each packet follows a binary framing format:
```text
+----------+----------+------------+------------+-----------+-----------+----------+---------------+
| Header   | Length   | Reserved   | Reserved   | CmdGroup  | CmdID     | SubID    | Payload Data  |
| 1 Byte   | 1 Byte   | 2 Bytes    | 1 Byte     | 1 Byte    | 1 Byte    | 1 Byte   | N Bytes       |
| 0xAA     | 0x07+N   | 0x00 0x00  | 0x00       | Group ID  | Command   | Sub ID   | Value / Tags  |
+----------+----------+------------+------------+-----------+-----------+----------+---------------+
```

### Protocol Command Table
- **Handshake Sequence**: `AA 07 00 00 00 01 01 00 00`
- **Battery Query**: `AA 07 00 00 06 01 F0 00 00` (Returns tags `0x01` Left, `0x02` Right, `0x03` Case with percentage & charging flags)
- **Notification Registration**: `AA 0C 00 00 05 02 04 05 00 04 01 02 03 04`
- **ANC Query**: `AA 07 00 00 0C 01 05 00 00`
- **ANC Mode Set**: `AA 0B 00 00 0C 02 04 05 00 03 01 00 01 <MODE>` (`0x01` ANC, `0x02` Transparency, `0x03` Off)
- **Low Latency Set**: `AA 0B 00 00 04 02 04 05 00 01 01 00 01 <0x01/0x00>`
- **Equalizer Set**: `AA 0B 00 00 0C 02 04 05 00 07 01 00 01 <PRESET_ID>`

---

## 🚀 Getting Started & Build Guide

### Prerequisites
- **Android Studio**: Ladybug (2024.2+) or later
- **JDK**: Java 17
- **Target SDK**: Android 15 (API 35) / Android 16 (API 36)
- **Minimum SDK**: Android 8.0 (API 26)

### Building the Project

```bash
# 1. Clone the repository
git clone https://github.com/danish019ah/BudsPro.git

# 2. Open project directory
cd BudsPro

# 3. Build Debug APK
./gradlew assembleDebug
```

The output APK will be placed at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## 🔐 Permissions Explained

- **`BLUETOOTH_CONNECT`**: Required on Android 12+ to detect paired audio devices and initiate RFCOMM socket connections.
- **`SYSTEM_ALERT_WINDOW`** (*Display Over Other Apps*): Required to render the floating frosted glass connection popup overlay over other applications.
- **`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`**: Ensures background service responsiveness when earbuds connect while the phone is locked.

---

## 🔍 GitHub Search Optimization (Topics)

If hosting this repository on GitHub, add the following topics under **Repository Settings -> About -> Topics** to maximize discovery:

`android` `kotlin` `jetpack-compose` `material3` `bluetooth` `rfcomm` `realme-buds` `oneplus-buds` `oppo-enco` `airpods-android` `active-noise-cancellation` `fast-pair` `battery-monitor` `companion-device` `spatial-audio` `equalizer` `touch-gestures` `open-source`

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
