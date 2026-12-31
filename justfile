# Harmona task runner. Run `just` to list recipes.

set shell := ["bash", "-euo", "pipefail", "-c"]

app_id := "com.xucenh.harmona"
debug_apk := "app/build/outputs/apk/debug/app-debug.apk"
release_apk_arm64 := "app/build/outputs/apk/release/app-arm64-v8a-release.apk"
release_apk_armv7 := "app/build/outputs/apk/release/app-armeabi-v7a-release.apk"
# Target device for adb recipes; defaults to tinydroid.
device := env("ANDROID_SERIAL", "localhost:5555")

# List available recipes
default:
    @just --list

# ---------- Builds (unrestricted; for humans) ----------

# Build the debug APK without systemd or resource limits
build:
    ./gradlew :app:assembleDebug

# Build the release APK without limits
release:
    ./gradlew :app:assembleRelease

# Run unit tests without limits
test:
    ./gradlew :app:testDebugUnitTest

# Run Android lint without limits
lint:
    ./gradlew :app:lintDebug

# Run debug build, unit tests, and lint without limits
check:
    ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug

# Run arbitrary Gradle task(s) without limits: just gradle clean
gradle *args:
    ./gradlew {{ args }}

# ---------- Limited builds (systemd scope; agents use these by default) ----------

# Build the debug APK under systemd CPU/memory/IO limits
build-limited: (gradle-limited ":app:assembleDebug")

# Build the release APK under systemd limits
release-limited: (gradle-limited ":app:assembleRelease")

# Run unit tests under systemd limits
test-limited: (gradle-limited ":app:testDebugUnitTest")

# Run Android lint under systemd limits
lint-limited: (gradle-limited ":app:lintDebug")

# Run debug build, unit tests, and lint under systemd limits
check-limited: (gradle-limited ":app:assembleDebug" ":app:testDebugUnitTest" ":app:lintDebug")

# Run arbitrary Gradle task(s) under systemd limits: just gradle-limited clean
gradle-limited *args:
    jobs=$(( $(nproc) / 2 )); \
    if (( jobs < 1 )); then jobs=1; fi; \
    if (( jobs > 4 )); then jobs=4; fi; \
    systemd-run --user --scope \
        -p CPUQuota=300% \
        -p CPUWeight=20 \
        -p IOWeight=20 \
        -p MemoryHigh=3500M \
        -p MemoryMax=4G \
        -- nice -n 15 ./gradlew --no-daemon --max-workers="$jobs" {{ args }}

# ---------- ADB / device ----------

# List connected adb devices
devices:
    adb devices -l

# Connect adb to tinydroid on localhost:5555
connect:
    adb connect localhost:5555

# Start tinydroid in the foreground (stop with Ctrl+C). Extra args: just emulator -- --share /music
emulator *args:
    ./emulator.sh {{ args }}

# Install the debug APK on the device
install serial=device:
    adb -s {{ serial }} install -r {{ debug_apk }}

# Install the release APK matching the device ABI
install-release serial=device:
    abi=$(adb -s {{ serial }} shell getprop ro.product.cpu.abi | tr -d '\r'); \
    case "$abi" in \
        arm64-v8a) apk="{{ release_apk_arm64 }}" ;; \
        armeabi-v7a|armeabi) apk="{{ release_apk_armv7 }}" ;; \
        *) echo "Unsupported device ABI: $abi" >&2; exit 1 ;; \
    esac; \
    adb -s {{ serial }} install -r "$apk"

# Uninstall the app from the device
uninstall serial=device:
    adb -s {{ serial }} uninstall {{ app_id }}

# Launch the app
launch serial=device:
    adb -s {{ serial }} shell am start -W -n {{ app_id }}/.MainActivity

# Force-stop the app
stop serial=device:
    adb -s {{ serial }} shell am force-stop {{ app_id }}

# Restart the app (force-stop then launch)
restart serial=device:
    adb -s {{ serial }} shell am force-stop {{ app_id }}
    adb -s {{ serial }} shell am start -W -n {{ app_id }}/.MainActivity

# Clear app data
clear-data serial=device:
    adb -s {{ serial }} shell pm clear {{ app_id }}

# Stream Harmona + AndroidRuntime logcat
logs serial=device *args:
    adb -s {{ serial }} logcat -s Harmona AndroidRuntime {{ args }}

# Save a screenshot (default /tmp/harmona.png)
screenshot path="/tmp/harmona.png":
    adb -s {{ device }} exec-out screencap -p > "{{ path }}"

# Pull the saved Harmona log from the device (default /tmp/harmona.log)
pull-log path="/tmp/harmona.log":
    adb -s {{ device }} pull /sdcard/Android/data/{{ app_id }}/files/logs/harmona.log "{{ path }}"

# Dump the current UI hierarchy (debug builds only)
ui-dump:
    adb -s {{ device }} shell uiautomator dump /sdcard/window.xml
    adb -s {{ device }} shell cat /sdcard/window.xml

# Run any adb command against the target device: just adb shell input tap 100 200
adb *args:
    adb -s {{ device }} {{ args }}

# Run an adb shell command on the target device
shell *args:
    adb -s {{ device }} shell {{ args }}
