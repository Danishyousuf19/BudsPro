# BudsPro 🎧✨

An open-source, spatial glass Android application for real-time battery monitoring, Active Noise Cancellation (ANC), touch gesture mapping, equalizer controls, and floating popup notifications for wireless earbuds and Bluetooth audio devices.

Designed for devices like **Realme Buds**, **OnePlus Buds**, **OPPO Enco**, **AirPods**, and standard Bluetooth headsets.

---

## ✨ Features

- 🔋 **Live Per-Bud Battery Telemetry**: Accurately tracks Left earbud, Right earbud, and Charging Case battery percentages and charging states via HeyTap RFCOMM vendor protocols, Google Fast Pair, and Android Untethered Metadata.
- 🎛️ **Sound & Touch Studio**:
  - **Equalizer Presets**: Toggle between Default, Bass Boost, Vocal Clarity, and Clear Treble modes.
  - **Touch Gesture Customization**: Rebind Double-Tap, Triple-Tap, and Long-Press actions for Left and Right earbuds independently.
  - **Low Latency / Gaming Mode**: Ultra-low audio latency mode for gaming and video sync.
  - **Wind Noise Reduction**: Outdoor wind rush suppression.
  - **3D Spatial Audio**: Spatial soundstage processing.
  - **Voice Enhancer & Bass Boost**: Speech clarity and hardware bass boost flags.
- 🔇 **Active Noise Cancellation (ANC)**: Instant switching between ANC, Transparency Mode, and Normal playback.
- 🔊 **Find My Earbuds**: Plays a high-frequency acoustic locator chirp routed directly to the active Bluetooth headset.
- 🪟 **Floating Glass Connection Popup**: Custom overlay popup with animated battery rings, hardware backdrop blur, and custom height/width/radius settings.
- 🎨 **Spatial Glass UI**: Clean monochrome AMOLED Dark Mode and Crisp Light Mode powered by Jetpack Compose.

---

## 🛠️ Architecture & Tech Stack

- **Language**: 100% Kotlin
- **UI Framework**: Jetpack Compose + Material 3
- **Async & Reactive**: Kotlin Coroutines & StateFlow
- **Bluetooth Stack**:
  - Custom RFCOMM Vendor Socket Channels (HeyTap / OPPO / OnePlus / Realme protocols)
  - Android Bluetooth Untethered Metadata API
  - Bluetooth HFP & A2DP Profile Proxy
- **System Overlay**: WindowManager System Alert Window with `OverlayManager`
- **Background Presence**: `CompanionDeviceService` & `BroadcastReceiver`

---

## 🚀 Getting Started

### Prerequisites
- **Android Studio**: Ladybug / 2024.2+ recommended
- **JDK**: Java 17
- **Target SDK**: Android 15 (API 35) / Android 16 (API 36)
- **Minimum SDK**: Android 8.0 (API 26)

### Building from Source

```bash
# Clone the repository
git clone https://github.com/<YOUR_GITHUB_USERNAME>/BudsPro.git

# Navigate to the project directory
cd BudsPro

# Build the debug APK
./gradlew assembleDebug
```

The compiled APK will be located at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## 🔐 Permissions Required

To operate properly, BudsPro requires:
1. **Bluetooth Connect (`BLUETOOTH_CONNECT`)**: Required on Android 12+ to detect paired audio devices and query battery.
2. **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)**: Required for showing the floating battery popup upon earbud connection.
3. **Unrestricted Background Access**: Recommended to ensure reliable connection triggers.

---

## 📜 License

```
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
