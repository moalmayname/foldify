# Foldify — Clean Wallpaper Auto-Folder Home Screen for Android

Foldify automatically discovers every installed app on your Android phone and organizes them by type directly into frosted glass folders over your real phone wallpaper—**with zero duplicates, zero Accessibility permissions, and instant automatic sorting**.

## Download APK

- **[Download Foldify-v2.0.0.apk](https://github.com/moalmayname/foldify/raw/main/releases/Foldify-v2.0.0.apk)** (Latest — Clean Wallpaper Auto-Folder Home Screen, Android 8.0 / API 26+)
- Also available directly inside this repository at [`releases/Foldify-v2.0.0.apk`](releases/Foldify-v2.0.0.apk).

## Quick Setup (100% Safe & Reversible)

1. Download and install `Foldify-v2.0.0.apk`.
2. Open **Foldify** — all your apps are already auto-sorted into category folders over your real wallpaper!
3. Tap **Set** on the top **"Set Foldify as Home Screen"** banner (opens Android's **Default Home app** picker) and choose **Foldify**.
   *(You can switch back to Motorola App Launcher anytime in Settings → Apps → Default apps → Home app—your original layout stays untouched.)*

## Key Features

- **Real Wallpaper Home Screen & Floating Glass Folders:**
  - Displays your real Android wallpaper with a live clock, date, frosted pill search bar, 3-column or 2-column auto-organized folders with live 2×2 app icon previews, and smooth floating folder popups.
- **Zero Duplicates:**
  - Essential apps (**Phone**, **Messages**, **Browser**, **Camera**) automatically sit in the frosted bottom dock and are excluded from the folder grid by default so every app appears in **exactly one place**.
- **3-Layer Offline Categorization (English, Arabic, Motorola & Regional Apps):**
  - Automatically classifies apps into **Social & Chat**, **Media & Video**, **Games**, **Work & Docs**, **AI & Smart Tools**, **Finance & Banking**, **Shopping**, **Photo & Design**, **Travel & Maps**, **News & Books**, **Health & Fitness**, and **Utilities & System**—including Arabic app names, Motorola built-ins, and Yemen/MENA regional apps.
- **Full Manual Control + Live Auto-Sorting:**
  - Long-press any app to move it to another folder, pin/remove from the Bottom Dock, pin to top of folder, view App Info, hide, or uninstall.
  - Create custom folders with custom colors and icons, or rename/recolor any auto-folder.
  - Automatically sorts newly installed apps into the right folder immediately via `PackageChangeReceiver`.

## Build from Source

```bash
./gradlew testDebugUnitTest assembleDebug
```
