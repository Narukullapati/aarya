# TV Launcher

A lightweight, ad-free Android TV home-screen replacement written in Kotlin
with Jetpack Compose for TV (`androidx.tv:tv-material`).

## Features

- Minimalist dark UI with a status bar (time, date, Wi-Fi/Ethernet status) and
  an always-accessible **Settings** button (`Settings.ACTION_SETTINGS`).
- **Favorites** row (pinned apps, persisted in SharedPreferences) plus a
  scrollable **All Apps** grid listing every activity that advertises
  `CATEGORY_LEANBACK_LAUNCHER` or `CATEGORY_LAUNCHER`.
- Full D-pad navigation: focused tiles scale up and draw a bright border
  (standard `LazyRow`/`LazyVerticalGrid` — the `TvLazy*` components were
  removed from `tv-foundation` before its stable release).
- Long-press any tile for an action sheet: **Pin/Remove from Favorites**,
  **App Info** (`ACTION_APPLICATION_DETAILS_SETTINGS`), or Cancel.
- Registers as a HOME replacement: `CATEGORY_HOME`, `CATEGORY_DEFAULT`, and
  `CATEGORY_LEANBACK_LAUNCHER` intent filters, plus `android:banner` for a
  clean entry in the TV app list.

## Build

Requires JDK 17 and the Android SDK (`platforms;android-35`, `build-tools`).
Point Gradle at the SDK via `local.properties` (`sdk.dir=...`) or
`ANDROID_HOME`.

On this machine a portable toolchain lives at `C:\aarya\tools`
(`jdk-17`, `android-sdk`); `local.properties` already points `sdk.dir` at it —
just export `JAVA_HOME` when building from Git Bash:

```bash
export JAVA_HOME='C:\aarya\tools\jdk-17'
export PATH="$PATH:/c/aarya/tools/android-sdk/platform-tools"   # for adb
```

```bash
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease    # app/build/outputs/apk/release/app-release.apk
```

Release signing is optional: if `release.keystore` + `keystore.properties`
(see `keystore.properties.template`) exist, they are used; otherwise the
release APK falls back to the debug signing config so it is still installable.

## Deploy over ADB

```bash
adb connect <tv-ip>:5555            # enable ADB/network debugging on the TV first

./scripts/tv-launcher.sh deploy     # bash — build + install + launch
scripts\tv-launcher.bat deploy      # cmd.exe equivalent

./scripts/tv-launcher.sh home       # make it the default launcher (API 29+)
```

Other commands: `install`, `launch`, `uninstall`, `logs`, `devices`
(pass an `adb-target` as the second arg to connect/`-s` first).

> **Note:** On some devices `cmd role add-role-holder android.app.role.HOME`
> is blocked for shell users; in that case the script opens the system home
> picker — select **TV Launcher** and choose "Always". If the stock launcher
> keeps taking over, disable/uninstall it first (varies by vendor).

## Layout

```
app/src/main/java/com/aarya/tvlauncher/
├── MainActivity.kt            # setContent entry point
├── model/TvApp.kt             # app model + launch intent
├── data/AppRepository.kt      # PackageManager query (leanback + launcher)
├── data/FavoritesStore.kt     # pinned apps persistence
├── util/DrawablePainter.kt    # Drawable -> Compose Painter
└── ui/
    ├── LauncherScreen.kt      # favorites row + all-apps grid + overlay wiring
    ├── StatusBar.kt           # clock/date/Wi-Fi + Settings button
    ├── AppTile.kt             # tv-material Card (click + long-click, focus visuals)
    ├── AppActionOverlay.kt    # long-press action sheet
    └── Theme.kt               # dark color scheme
```
