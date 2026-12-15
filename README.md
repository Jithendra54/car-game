# Apex Neon — 3D Street Racing for Android

[![Android APK Release](https://img.shields.io/badge/Download-Android%20APK-00F0FF?style=for-the-badge&logo=android&logoColor=0A0D16)](https://github.com/Jithendra54/car-game/releases/latest/download/apex-neon-android.apk)
![Android Min SDK](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-00E676?style=for-the-badge)
![OpenGL ES 3.0](https://img.shields.io/badge/OpenGL%20ES-3.0%20PBR-FF2A85?style=for-the-badge)
![Kotlin Jetpack Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-FFB800?style=for-the-badge)

**Apex Neon** is a high-speed 3D street racing game built with **Kotlin**, **Jetpack Compose**, and a custom **OpenGL ES 3.0 PBR** engine. Race through dense neon-lit alley circuits and enclosed subway underpass sprints, customize six distinct hypercars in an interactive 3D showroom, compete in live multiplayer lobbies, and climb the monthly tournament leaderboard to unlock the **Top-3 VIP Host Lounge**.

---

## 📸 Game Photos: Cars & Street Map

### Midnight Hypercar Fleet & 3D Garage
![Apex Neon Car Lineup](docs/images/car_lineup.jpg)

![Apex Neon Hero Hypercar](docs/images/car_hero.jpg)

### Street Circuits & Subway Underpass Map
![Apex Neon Street Race Map](docs/images/street_map_overview.jpg)

---

## 📲 Download & Install (Android APK)

### Latest Stable Release: v1.0.1

| Release | Tag | APK Download |
| :--- | :--- | :--- |
| **Apex Neon v1.0.1** | [`v1.0.1`](https://github.com/Jithendra54/car-game/releases/tag/v1.0.1) | **[Download v1.0.1 APK](https://github.com/Jithendra54/car-game/releases/download/v1.0.1/apex-neon-android.apk)** |

> **Always download the latest version:** [Download latest APK](https://github.com/Jithendra54/car-game/releases/latest/download/apex-neon-android.apk) · [View all releases](https://github.com/Jithendra54/car-game/releases)

*Also rebuilt automatically by the [GitHub Actions release workflow](.github/workflows/release-apk.yml) as a versioned APK on the repository's **Releases** page.*

### How to Install on Your Android Device
1. Open the **[Direct APK Download Link](https://github.com/Jithendra54/car-game/releases/latest/download/apex-neon-android.apk)** on your Android phone or tablet (Android 7.0+ with OpenGL ES 3.0 support).
2. Download **`apex-neon-android.apk`**.
3. Open the downloaded `.apk` file from your browser or **Files** app.
4. If prompted, tap **Settings** and allow **Install unknown apps** for your browser/file manager.
5. Tap **Install** and launch **Apex Neon**.

---

## 🎮 Controls

**Apex Neon** supports both **Manual** driving and **TouchDrive (`TD ON`)** steering assist, playable with on-screen touch pedals or a physical/emulator keyboard.

### On-Screen Touch Controls
- **Left / Right (`LEFT` / `RIGHT`)**: Steer smoothly through corners (switches to `LANE ◄` / `► LANE` lane selection when **TouchDrive** is active).
- **Up Arrow (`▲ ACCEL`)**: Hold to accelerate in Manual mode; release to coast with engine braking. (In TouchDrive mode, throttle engages automatically unless Brake is held.)
- **Down Arrow (`▼ BRAKE` / `DRIFT`)**: Decelerate when driving straight, or tap/hold while steering at speed to initiate a drift and recharge Nitro.
- **Nitro (`NITRO` / `SHOCK`)**: Tap to ignite blue Nitro boost; double-tap or activate at full bar (`≥ 92%`) to unleash **Purple Shockwave**.
- **Top HUD Controls**: Toggle **TouchDrive (`MANUAL` / `TD ON`)**, cycle **4 Camera Angles** (`Chase`, `Far Chase`, `Hood`, `Cinematic`), or switch **Graphics Quality** & **Time of Day** mid-race (automatically condensed into an expandable top-left corner pill menu when rotated to landscape).

### Hardware Keyboard / Emulator Keys
| Action | Key Bindings |
| :--- | :--- |
| **Accelerate** | `Up Arrow` (`↑`) or `W` |
| **Brake / Drift** | `Down Arrow` (`↓`) or `S` |
| **Steer Left / Lane Left** | `Left Arrow` (`←`) or `A` |
| **Steer Right / Lane Right** | `Right Arrow` (`→`) or `D` |
| **Nitro / Shockwave** | `Space`, `N`, or `Shift` |

---

## 🏁 Street Circuits & Subway Sprints

| Track Name | Format | Highlights |
| :--- | :--- | :--- |
| **Neon Alley Circuit** | Circuit (2 Laps • 2.8 km) | Monthly Tournament track with storefront canyons, illuminated zebra crosswalks, traffic gantries & subway bore |
| **Subway Underpass Sprint** | Point-to-Point (2.4 km) | High-speed metro tunnel corridors with overhead LED strips, jet exhaust fans, portal arches & tight alley hairpins |
| **Midnight Expressway** | Circuit (2 Laps • 3.1 km) | Wide wet-asphalt expressway with highway cantilever boards, wet puddle reflections & sweeping apex-curb corners |
| **Shinjuku Alley Dash** | Point-to-Point (2.2 km) | Narrow backstreet neon corridor featuring dual subway tunnels, cat's-eye studs & vertical blade signs |

---

## 🏎️ 6 Distinct Cars & 3D Garage Showroom

Each unlockable car uses its own bespoke 3D marquee-inspired body silhouette, canopy, aero kit, headlight/taillight signature, and exhaust cluster with volumetric afterburner flame jets:

| Car Model | Tier | Base Top Speed | Unlock Cost | Signature 3D Design |
| :--- | :--- | :--- | :--- | :--- |
| **BMW M4 CSL GT** | Street | 286 km/h | Starter (Free) | Vertical kidney grille, M-tri-stripe accents, power-dome hood, ducktail & staggered quad exhausts |
| **AMG GT Black Series** | GT Class | 322 km/h | 3,500 CR | Long hood, Panamericana vertical-slat grille, dual-tier carbon GT wing & quad exhausts |
| **Ferrari SF90 XX** | GT Class | 348 km/h | 7,500 CR | F1 nose bridge, flying aero buttresses, crimson V8 engine bay, quad square taillights & twin high center pipes |
| **Lamborghini Revuelto** | Prototype | 374 km/h | 14,000 CR | Razor origami wedge, Y-signature DRL/taillights, hex V12 louvers & high twin center exhausts |
| **Porsche 911 GT3 RS** | Hypercar | 398 km/h | 24,000 CR | Raised front fender barrels, round PDLS headlamps, swan-neck wing & full-width crimson lightbar |
| **Apex Hyperion Jesko** | Hypercar | 430 km/h | 40,000 CR | Flagship hypercar with roof snorkel intake, dihedral boomerang wing & central megaphone exhaust |

### Garage Customization & Physics Tuning
- **Live 3D Orbit Showroom**: Drag to orbit 360° around your car or snap to **Hero 3/4**, **Side**, **Rear**, and **Front** camera angles.
- **Performance Upgrades (Tier 1–5)**: Top Speed, Acceleration, Handling, and Nitro capacity.
- **Physics Tuning Sliders**: Gear Ratio, Suspension Stiffness, Drift Bias, and Aero Downforce.
- **Visual Styling**: Metallic clear-coat body paint, custom neon underglow, and 4 rim styles (`Carbon Aero`, `Neon Forged`, `Gold Mesh`, `Titan Split-5`).

---

## ✨ Graphics Engine & Modes

- **OpenGL ES 3.0 PBR Pipeline**: Metallic clear-coat paint, twill carbon fibre, smoked glass, wet puddle reflections, PCF dynamic shadows, HDR bloom, motion blur, depth of field, and ACES filmic tone mapping.
- **Scalable Quality Presets**: `LOW`, `MEDIUM`, `HIGH`, and `ULTRA`.
- **Time-of-Day Presets**: `Live Cycle`, `Midnight Neon`, `Golden Sunset`, `Dusk Twilight`, and `Cyber Overcast`.
- **Online Features**: Real-time **Multiplayer Race Lobbies**, **Monthly Tournament** podium rankings, and **Top-3 VIP Chat + Host Direct Inbox** (`jvienu549584@gmail.com`).

---

## 🔥 Firebase & Local Build Setup

### Prerequisites
- **Android Studio** (or **JDK 21** + **Android SDK Platform 36**)
- A Firebase project with **Anonymous Authentication** and **Cloud Firestore** enabled

### 1. Configure Firebase
1. Create a project in the [Firebase Console](https://console.firebase.google.com/) and register an Android app with package name **`com.aistudio.apexneon.vrtxqz`**.
2. Add your SHA-1 / SHA-256 signing fingerprints (for the included debug keystore, decode `debug.keystore.base64` -> `debug.keystore` and inspect with `keytool -list -v -keystore debug.keystore -storepass android`).
3. Download **`google-services.json`** and place it at `app/google-services.json` (replacing the existing file if using your own Firebase project).
4. In Firebase Console → Authentication → Sign-in method, enable **Anonymous**. The game creates a guest account automatically; no Google sign-in is shown or required. Guest sessions remain signed in on this device; the in-game sign-out control has been removed.
5. Deploy the security rules included at the repository root:
   ```bash
   firebase deploy --only firestore:rules
   ```

### 2. Optional Environment File
If adding custom secrets locally, copy `.env.example` to `.env` (never commit `.env` or API keys to Git).

### 3. Build & Test Locally
```bash
# Restore the project debug keystore (if not present)
base64 -d debug.keystore.base64 > debug.keystore

# Run unit tests
./gradlew :app:testDebugUnitTest --tests "com.example.PhysicsAndGarageUnitTest" --tests "com.example.ExampleUnitTest"

# Build installable APK
./gradlew :app:assembleDebug
```
The compiled APK is output to `app/build/outputs/apk/debug/app-debug.apk`.
