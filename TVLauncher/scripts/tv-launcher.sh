#!/usr/bin/env bash
# TV Launcher ADB helper. Usage:
#   ./scripts/tv-launcher.sh <command> [adb-target]
#
# Commands:
#   build      - assembleDebug (assembleRelease with BUILD=release env)
#   install    - adb install -r the newest built APK
#   launch     - start the launcher activity
#   home       - set the app as the default HOME launcher (role manager, API 29+;
#                falls back to the system home-picker otherwise)
#   uninstall  - adb uninstall the package
#   logs       - adb logcat filtered to this app + FATAL exceptions
#   deploy     - build + install + launch
#   devices    - adb devices
#
# [adb-target] is optional, e.g. "192.168.1.50:5555" — it runs `adb connect`
# first when it looks like a network target.
set -euo pipefail
cd "$(dirname "$0")/.."

PKG="com.aarya.tvlauncher"
ACTIVITY=".MainActivity"
DEBUG_APK="app/build/outputs/apk/debug/app-debug.apk"
RELEASE_APK="app/build/outputs/apk/release/app-release.apk"
TARGET="${2:-}"

need_adb() {
    command -v adb >/dev/null 2>&1 || {
        echo "adb not found on PATH. Install Android platform-tools or set ANDROID_HOME." >&2
        exit 1
    }
    if [ -n "$TARGET" ]; then
        case "$TARGET" in
            *:*) adb connect "$TARGET" ;;
            *)   adb -s "$TARGET" wait-for-device ;;
        esac
    fi
}

apk_path() {
    if [ -f "$RELEASE_APK" ]; then echo "$RELEASE_APK";
    elif [ -f "$DEBUG_APK" ]; then echo "$DEBUG_APK";
    else echo "No APK built yet. Run: $0 build" >&2; exit 1; fi
}

adb_cmd() {
    if [ -n "$TARGET" ] && [[ "$TARGET" != *:* ]]; then adb -s "$TARGET" "$@"; else adb "$@"; fi
}

cmd="${1:-}"
case "$cmd" in
    build)
        if [ "${BUILD:-debug}" = "release" ]; then ./gradlew assembleRelease
        else ./gradlew assembleDebug; fi
        ;;
    install)
        need_adb
        echo "Installing $(apk_path)"
        adb_cmd install -r "$(apk_path)"
        ;;
    launch)
        need_adb
        adb_cmd shell am start -n "$PKG/$ACTIVITY"
        ;;
    home)
        need_adb
        if adb_cmd shell cmd role add-role-holder android.app.role.HOME "$PKG" 2>/dev/null; then
            echo "Default HOME set to $PKG"
        else
            echo "Role manager unavailable (pre-API 29?). Opening the home-picker —" \
                 "select 'TV Launcher' then 'Always'."
            adb_cmd shell am start -a android.intent.action.MAIN -c android.intent.category.HOME
        fi
        ;;
    uninstall)
        need_adb
        adb_cmd uninstall "$PKG"
        ;;
    logs)
        need_adb
        adb_cmd logcat --pid="$(adb_cmd shell pidof -s "$PKG" | tr -d '\r')" 2>/dev/null \
            || adb_cmd logcat -s "AndroidRuntime:E" "TVLauncher:V"
        ;;
    deploy)
        "$0" build
        need_adb
        adb_cmd install -r "$(apk_path)"
        adb_cmd shell am start -n "$PKG/$ACTIVITY"
        ;;
    devices)
        need_adb
        adb devices -l
        ;;
    *)
        sed -n '2,20p' "$0"
        exit 1
        ;;
esac
