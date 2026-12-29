# Foldify — Smart Automatic App Folder Organizer for Android

Foldify automatically discovers all installed apps on your Android device and organizes them by type into clean, ready-to-use folders—**without replacing your existing phone launcher**.

## Download APK

- **[Download Foldify-v1.1.0.apk](https://github.com/moalmayname/foldify/raw/main/releases/Foldify-v1.1.0.apk)** (Latest — includes **Motorola / Stock Launcher Real Home Screen Auto-Organizer**, Android 8.0 / API 26+)
- Also available directly inside this repository at [`releases/Foldify-v1.1.0.apk`](releases/Foldify-v1.1.0.apk).

## Real Home Screen Auto-Organizer (Motorola / Launcher3 — Zero Duplicates)

1. Open **Foldify** and tap **Organize Real Home Screen** at the top.
2. On Android 13+, tap **1. App Info** → top-right `⋮` menu → **Allow restricted settings** (required once for sideloaded APKs).
3. Tap **2. Accessibility** → enable **Foldify Home Auto-Organizer**.
4. Tap **Preview Scan** first to inspect what Foldify sees on your Motorola home pages without moving anything, then tap **Organize Now** to automatically drag loose apps directly into real named Motorola folders so the loose icons disappear!

## Key Features

- **Instant Automatic App Categorization** (`AppCategorizer`):
  - **Layer 1 (Known App Registry):** Instantly recognizes popular global and regional apps (Social & Chat, Media & Video, Games, Work & Docs, AI & Smart Tools, Finance & Banking, Shopping, Photo & Design, Travel & Maps, News & Books, Health & Fitness, Utilities & System).
  - **Layer 2 (Android OS Category API):** Uses `ApplicationInfo.category` and legacy game flags.
  - **Layer 3 (Smart Keyword Heuristics):** Analyzes package names and app labels to classify unfamiliar or regional apps automatically.
- **Keep Your Existing Launcher — Put Folders Directly on Your Home Screen:**
  - **1-Tap Pinned Folder Icons:** Tap the pin button on any folder to place a native-looking folder icon (with a live 2×2 preview of the folder's top 4 apps) directly onto your current home screen. Tapping it opens a fast floating folder popup (`FolderPopupActivity`) right over your wallpaper.
  - **Resizable Home Screen Folder Widgets:** Long-press your home screen → **Widgets** → **Foldify → Smart App Folder** to display any auto-organized folder right on your home screen with 1-tap app launching.
- **Full Manual Control + Live Auto-Sorting:**
  - Create custom folders with custom colors and icons.
  - Rename or restyle any auto-generated folder.
  - Long-press any app to move it to another folder, pin it to Favorites, hide it, view Android App Info, or uninstall it.
  - Automatically detects newly installed or uninstalled apps via `PackageChangeReceiver` and sorts them into the right folder while keeping your manual edits intact.

## Build & Install

Requirements: Android Studio Ladybug+ (or JDK 17+ & Android SDK 35), Android 8.0 (API 26) or newer.

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

Install onto a connected Android phone via ADB:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
