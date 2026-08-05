# AudioStream Android Client App

[![Android](https://img.shields.io/badge/Platform-Android%208.0%2B%20%28API%2026%2B%29-3DDC84.svg?style=flat&logo=android)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin%202.0-7F52FF.svg?style=flat&logo=kotlin)](https://kotlinlang.org/)
[![UI Framework](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg?style=flat&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Codec](https://img.shields.io/badge/Decoder-Native%20MediaCodec%20Opus-orange.svg)](https://opus-codec.org/)
[![License](https://img.shields.io/badge/License-GPL--3.0-green.svg)](LICENSE)

**AudioStream Client** is a modern, high-performance Android companion application designed to turn your Android smartphone or tablet into a low-latency, real-time wireless audio receiver over your Local Area Network (LAN / Wi-Fi).

It pairs seamlessly with the **[AudioStream Server](https://github.com/CodeBorisDev/AudioStream)** Windows desktop application, receiving binary UDP audio streams, decoding Opus compressed audio on-device using Android's native `MediaCodec` pipeline, and delivering smooth playback through `AudioTrack`.

---

## 🚀 What Is It?

AudioStream Client transforms your phone into a high-fidelity wireless headset, speaker, or receiver for your PC. Whether you want to listen to games, music, movies, or system sound away from your desk, AudioStream streams your desktop audio directly to your mobile device over Wi-Fi without needing internet or third-party audio servers.

### Key Features

- **Sub-Millisecond & Low-Latency Streaming**: Built with an optimized lock-free Jitter Buffer to ensure continuous audio streaming with zero drift or popping.
- **Native Opus Hardware Decoding**: Utilizes Android's high-efficiency `MediaCodec` hardware decoder for low-power 48 kHz stereo Opus audio processing.
- **Auto-Discovery via UDP Broadcast**: Automatically scans and detects active **AudioStream Servers** operating on your local network.
- **Modern Jetpack Compose UI**: Clean Material 3 dark-themed user interface featuring smooth transitions, live audio level meters, and tabbed navigation.
- **Real-time Diagnostic Telemetry**: Displays live stream stats including round-trip time (ping latency), bandwidth usage (kbps), packet loss percentage, and buffer depth.
- **Custom Server Profiles**: Save multiple server profiles for quick manual connections.
- **Screen Wake Lock Option**: Optional toggle to keep the screen awake during active listening sessions.

---

## 🏗️ Architecture & Data Flow

```
┌───────────────────────────────────────┐
│     Windows Audio Output (WASAPI)     │  Captured System PCM Audio
└───────────────────┬───────────────────┘
                    │
                    ▼  AudioStream Windows Desktop Server
┌───────────────────────────────────────┐
│       Opus DSP & UDP Sender           │  Opus Compression + UDP Datagrams
└───────────────────┬───────────────────┘
                    │
                    ▼  Wi-Fi / LAN (UDP Port 5000)
┌───────────────────────────────────────┐
│     AudioStream Android Client        │  UDP Receiver Engine
└───────────────────┬───────────────────┘
                    │
                    ▼  Jitter Buffer & MediaCodec
┌───────────────────────────────────────┐
│     Opus Decoder & AudioTrack         │  Sub-millisecond Playback
└───────────────────┬───────────────────┘
                    │
                    ▼
          [ Device Speakers / Headphones ]
```

---

## 🔗 Companion Desktop Server

AudioStream Mobile Client requires the **AudioStream Windows Desktop Server** to stream audio from your PC.

- **Desktop Server GitHub Repository**: [CodeBorisDev/AudioStream](https://github.com/CodeBorisDev/AudioStream)
- **Desktop Server Documentation**: See [AudioStream Server README](https://github.com/CodeBorisDev/AudioStream/blob/main/README.md) for server installation and usage.

---

## 📱 How to Install on Your Phone

### Option A: Install via Pre-built APK (Recommended)

1. Download the latest `app-release.apk` (or `app-debug.apk`) from the [GitHub Releases](https://github.com/CodeBorisDev/AudioStream-Android/releases) page.
2. Transfer the `.apk` file to your Android phone or open the download link directly on your mobile device browser.
3. Tap on the `.apk` file to install it.
   - *Note: If prompted, allow your file manager/browser permission to **Install Unknown Apps** in Android settings.*
4. Launch **AudioStream** from your app drawer.

### Option B: Install via Android Studio / ADB

If your phone is connected to your PC with USB Debugging enabled:

```bash
# Using ADB command line
adb install path/to/app-release.apk
```

Or click the **Run 'app'** (Green Play Button) inside Android Studio.

---

## 🛠️ How to Build from Source

### Prerequisites

- **Android Studio**: Ladybug (2024.2+) or newer
- **JDK**: Java Development Kit 11 or higher (JDK 17/21 recommended)
- **Android SDK**: Target SDK 36 (Minimum SDK 26 - Android 8.0 Oreo)
- **Gradle**: 8.x with Kotlin 2.0+

### Build Steps

1. **Clone the Repository**:
   ```bash
   git clone https://github.com/CodeBorisDev/AudioStream-Android.git
   cd AudioStream-Android
   ```

2. **Open in Android Studio**:
   - Launch Android Studio and click **Open**.
   - Navigate to the cloned folder and select `AudioStream App`.
   - Wait for Gradle sync to complete.

3. **Build APK via Command Line**:
   - **Debug Build**:
     ```bash
     ./gradlew assembleDebug
     ```
     The generated APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

   - **Release Build**:
     ```bash
     ./gradlew assembleRelease
     ```
     The generated APK will be at `app/build/outputs/apk/release/app-release.apk`.

---

## 📖 How to Use

1. **Prepare Your Local Network**:
   - Ensure your Android phone and Windows PC are connected to the same Wi-Fi or Local Area Network (LAN).

2. **Start AudioStream Server on PC**:
   - Open **AudioStream Server** on your Windows PC.
   - Click **Start** to begin capturing audio. Note your PC's IP address and Port displayed in the server status card (e.g., `192.168.1.101:5000`).

3. **Connect from AudioStream Android App**:
   - Open the **AudioStream** app on your Android device.
   - **Auto-Discovery**: Go to the **Devices** tab and tap **Scan**. Tap on your PC when discovered to connect immediately.
   - **Manual Connection**: On the **Home** tab, enter your PC's IP address and Port, then tap **Connect**.

4. **Enjoy Low-Latency Wireless Audio**:
   - Plug in headphones or listen through your mobile phone speakers!
   - Monitor connection telemetry (ping, bitrate, buffer status) in real time on the Home screen.

---

## 📂 Project Structure

```
AudioStream App/
├── app/
│   ├── src/main/
│   │   ├── java/me/salman/audiostream/
│   │   │   ├── core/                  # Core engines (UDP Receiver, Jitter Buffer, Opus Decoder, AudioTrack Playback)
│   │   │   │   ├── audio/             # DecoderWorker, OpusDecoder, PlaybackEngine, JitterBuffer
│   │   │   │   └── network/           # UdpReceiver, ConnectionManager, DiscoveryManager, Protocol Headers
│   │   │   ├── model/                 # Data models (AudioMetrics, ConnectionState, ServerInfo, AppSettings)
│   │   │   ├── repository/            # Settings, Device, & Connection repositories
│   │   │   ├── ui/                    # Jetpack Compose UI screens (Home, Devices, Settings, About) & Theme
│   │   │   └── viewmodel/             # ViewModels for UI state management
│   │   └── AndroidManifest.xml        # Network permissions & Activity configuration
│   └── build.gradle.kts               # Application level Gradle build configuration
├── build.gradle.kts                   # Root build script
├── settings.gradle.kts                # Gradle settings & plugin management
└── README.md                          # Project documentation
```

---

## 📄 License

This project is licensed under the **GPL-3.0 License**. See the [LICENSE](LICENSE) file for details.

---

## 🔗 Related Links

- **Android App Repository**: [https://github.com/CodeBorisDev/AudioStream-Android](https://github.com/CodeBorisDev/AudioStream-Android)
- **Windows Server README**: [AudioStream Server Documentation](https://github.com/CodeBorisDev/AudioStream/blob/main/README.md)
