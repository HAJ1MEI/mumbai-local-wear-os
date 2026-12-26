# Mumbai Local for Wear OS (MumbaiLocalWO) 🚆⌚

[![Wear OS](https://img.shields.io/badge/Wear%20OS-API%2030%2B-blue.svg)](https://developer.android.com/wear)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-purple.svg)](https://kotlinlang.org/)
[![Material 3](https://img.shields.io/badge/Material%203-Wear%20Compose-green.svg)](https://developer.android.com/jetpack/compose)
[![Release](https://img.shields.io/github/v/release/HAJ1MEI/mumbai-local-wear-os?include_prereleases&color=orange)](https://github.com/HAJ1MEI/mumbai-local-wear-os/releases)
[![Timetable Pipeline](https://github.com/HAJ1MEI/mumbai-local-wear-os/actions/workflows/update_timetable.yml/badge.svg)](https://github.com/HAJ1MEI/mumbai-local-wear-os/actions/workflows/update_timetable.yml)
[![License](https://img.shields.io/badge/License-Apache%202.0-brightgreen.svg)](LICENSE)

An offline-first, standalone Wear OS application for Mumbai Suburban Railway commuters. Designed specifically for circular smartwatches with Jetpack Compose for Wear OS and Material 3, delivering sub-second timetable lookups, real-time crowdsourced live tracking, and over-the-air timetable updates.

---

## 📸 Overview & Design

Built for a quick glance on the platform:
- **Your next train first**: the app opens on the next departure for your last route, with a live countdown.
- **Amber on black**, after the platform indicator boards. Amber always means "next train" or "main action".
- **Round-screen lists** that scroll with the rotating bezel or crown, and shrink towards the edges.
- **Follows the watch**: 12- or 24-hour times and system text size.

---

## ✨ Features

### 1. 📴 Offline timetable
- Bundled SQLite timetable for the Central, Western, Harbour, Trans-Harbour, Uran and Diva–Vasai–Panvel lines: 3,100+ trains, 142 stations and 53,000+ stops.
- Aware of operating days. The service day runs from 03:00 to 02:59, so trains after midnight stay with the evening they belong to.

### 2. 🏠 Home
- Next train on your last route: time, countdown, train type, platform, arrival and live delay, plus the ones after it.
- One tap for the return trip, and saved routes.

### 3. 🔍 Plan a trip
- Pick From, then To. Find stations by voice or keyboard, from recent ones, or by jumping to a letter.
- Trains are listed from the next one onwards. Filter by Fast, Slow or AC.
- When direct trains are scarce, the planner finds the best change across every shared station, allows at least 5 minutes between trains, and warns when a late first train could break the connection.

### 4. 🚉 Station board
- Every direction from a station with its next departure, then the full list of trains.

### 5. 📡 Live status
- Delay and position from the crowdsourced tracking network (Central, Western and Harbour lines).
- Late trains stay listed until they really leave, and are ordered by expected departure.
- Responses are cached for a minute. Automatic loading can be turned off in Settings.

### 6. 🗺️ Train details
- Line diagram of the stops on your ride, the train's live position, platforms, and which side the doors open.

### 7. ⌚ Tile and complication
- The next trains on your last route, one swipe away or on the watch face. They use timetable times and move on by themselves as trains leave.

### 8. 🔄 Over-the-air timetable updates
- **Settings → Update timetable** downloads the latest timetable, checks its SHA-256, integrity and tables, then swaps it in. If anything fails, the current timetable stays.

---

## 🛠️ Technology Stack & Architecture

| Layer | Technologies |
|---|---|
| **Platform** | Wear OS 3.0+ (Min API 30, Target API 37) |
| **Language** | Kotlin 2.2 |
| **UI** | Compose for Wear OS, Wear Material 3, ProtoLayout tiles |
| **Concurrency** | Kotlin Coroutines, StateFlow |
| **Database** | Android SQLite with atomic file swap |
| **Networking** | OkHttp 4 |

### Directory Structure

```
app/src/main/java/com/example/mumbailocalwo/
├── data/            # SQLite queries, models, preferences, TimetableRepository
├── domain/          # Service-day time, connection planner, filters, station search (no Android UI)
├── live/            # Live tracking client, cache, parser, train position
├── net/             # Network retry
├── update/          # Timetable download, validation and install
├── tile/            # Next-trains tile
├── complication/    # Next-train watch face complication
└── presentation/
    ├── components/  # List scaffold, journey card, live tracker, clock
    ├── home/        # Next train and shortcuts
    ├── picker/      # Station picker
    ├── departures/  # Trip results, station boards, directions
    ├── train/       # Train details, trips with a change
    ├── settings/    # Settings
    ├── update/      # Update progress
    └── theme/       # Colours
```

---

## 🤖 Automated Upstream Timetable Pipeline (Zero-Cost CI/CD)

The timetable data pipeline runs **fully autonomously** via GitHub Actions with zero server maintenance:

```text
GitHub Actions Cron (Once a Day)
       ↓
Fetch Upstream Mobond OTA package (https://cdn.mobond.com/mi/mumbaidb.zip)
       ↓
Inspect version.txt vs sourceVersion in timetable/metadata.json
       ↓
If unchanged ──→ Stop (0 compute waste)
       ↓
If newer:
  1. Extract suburban rail binary assets (local/)
  2. Run extract_mumbai_local_timetable.py
  3. Run generate_watch_db.py (builds mumbai-watch.db)
  4. Run validate_watch_db.py (checks PRAGMA integrity, foreign keys, row minimums)
  5. Calculate SHA-256 and update timetable/metadata.json
  6. Automatically commit and push to main branch
```

### Wear OS Client Behavior
- Update checking on the watch is **strictly on-demand / manual** via **Settings → Update timetable**.
- **No battery-draining background polling**: The watch avoids running unnecessary background workers or wake locks, preserving smartwatch battery life while ensuring commuters can grab updates whenever desired.

### 📊 Viewing Cron Runs, Status & Logs

#### 1. Via Web Browser (GitHub Actions UI)
- All automated daily cron runs, manual triggers, and execution histories are available at:  
  👉 **[GitHub Actions — Automated Timetable Update Pipeline](https://github.com/HAJ1MEI/mumbai-local-wear-os/actions/workflows/update_timetable.yml)**
- Click on any run to inspect:
  - **Summary**: Upstream version compared, whether an update was required, train/station counts, and SHA-256 checksum.
  - **Full Step Logs**: Real-time console output from extraction, database generation, and SQLite integrity validation.

#### 2. Via GitHub CLI (`gh`)
You can monitor and trigger the pipeline directly from your terminal:

```bash
# List all recent cron and manual runs
gh run list --workflow=update_timetable.yml

# View the full execution log of a specific run
gh run view <RUN_ID> --log

# Watch a currently running pipeline in real time
gh run watch <RUN_ID>

# Trigger a manual update check immediately
gh workflow run update_timetable.yml

# Force a complete rebuild and publish regardless of version stamp
gh workflow run update_timetable.yml -f force=true
```

---

## 📲 Installation

### Option 1: Download Pre-built APK (Recommended)

1. Download `mumbai-local-2.0.apk` from the [latest GitHub release](https://github.com/HAJ1MEI/mumbai-local-wear-os/releases/latest).
2. Install to your smartwatch using **Wireless ADB** or **Bugjaeger** (steps below).

> **Updating from 1.x:** version 2.0 uses a new signing key, so uninstall the old app first with `adb uninstall com.example.mumbailocalwo`. This clears saved routes. The same applies to a copy you built from source.

---

### Option 2: Install via Wireless ADB (Samsung Galaxy Watch & Pixel Watch)

#### Step 1: Enable Developer Options & Wireless Debugging
1. On your smartwatch, go to **Settings** → **About watch** → **Software info**.
2. Tap **Software version** 7 times until you see the message *"Developer mode turned on"*.
3. Go back to **Settings** → **Developer options**.
4. Enable **ADB debugging**.
5. Scroll down and enable **Wireless debugging**.
6. Ensure the watch is connected to the same Wi-Fi network as your computer.

#### Step 2: Pair Device (First Time Only)
1. In **Wireless debugging**, tap **Pair new device**.
2. Note the **IP address & Port** (e.g. `192.168.0.144:38409`) and the **6-digit Wi-Fi pairing code** displayed on your watch.
3. Open a terminal on your computer and run:
   ```bash
   adb pair <WATCH_IP>:<PAIRING_PORT> <PAIRING_CODE>
   # Example:
   # adb pair 192.168.0.144:38409 190392
   ```
4. You should see: `Successfully paired to 192.168.0.144:38409`.

#### Step 3: Connect and Install
1. Look at the main **Wireless debugging** screen for the connection port under **IP address & Port** (note: this port is usually different from the pairing port).
2. Connect to the watch:
   ```bash
   adb connect <WATCH_IP>:<CONNECTION_PORT>
   # Example:
   # adb connect 192.168.0.144:46137
   ```
3. Verify connection:
   ```bash
   adb devices
   # Should list: 192.168.0.144:46137 device
   ```
4. Install the application:
   ```bash
   adb -s <WATCH_IP>:<CONNECTION_PORT> install -r mumbai-local-2.0.apk
   ```

---

### Option 3: Install via Bugjaeger (From Android Phone)
If you don't have a PC nearby, you can install the APK directly from your Android phone:
1. Install **Bugjaeger** from the Google Play Store on your Android phone.
2. Enable Wireless Debugging on your watch.
3. Pair and connect Bugjaeger to your watch over Wi-Fi.
4. In the **Packages** tab, tap **+ (Install)**, select the downloaded `mumbai-local-2.0.apk`, and install.

---

## 🔨 Building from Source

### Prerequisites
- **Android Studio** (Ladybug / Koala or newer recommended)
- **JDK 17 or JDK 21**
- **Android SDK API 34** with Wear OS system images

### Clone and Compile

```bash
# Clone the repository
git clone https://github.com/HAJ1MEI/mumbai-local-wear-os.git
cd mumbai-local-wear-os

# Build Debug APK
./gradlew assembleDebug

# Output APK path:
# app/build/outputs/apk/debug/app-debug.apk
```

### Install directly to connected device / emulator:

```bash
./gradlew installDebug
```

---

## 🚂 Lines & Networks Supported

- **Central Railway (CR)**: CSMT ↔ Dadar ↔ Kurla ↔ Thane ↔ Kalyan ↔ Karjat / Kasara / Khopoli
- **Western Railway (WR)**: Churchgate ↔ Dadar ↔ Bandra ↔ Andheri ↔ Borivali ↔ Virar ↔ Dahanu Road
- **Harbour Line (HR)**: CSMT ↔ Vadala Road ↔ Kurla ↔ Vashi ↔ Panvel / Goregaon
- **Trans-Harbour Line**: Thane ↔ Vashi / Nerul ↔ Panvel

---

## 📄 License

This project is licensed under the Apache License 2.0 - see the [LICENSE](LICENSE) file for details.
