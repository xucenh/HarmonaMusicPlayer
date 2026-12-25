#!/usr/bin/env bash
# Starts the Android emulator with a low-resource AVD so the host stays responsive.
#
# Defaults (measured on this 15 GiB laptop):
#   - 720x1280 @ 320dpi screen, 2 cores, 2048 MB requested guest RAM
#     (the emulator raises it to the system image's minimum; 4096 MB for the
#     installed API 37 Play Store image)
#   - SwiftShader software GPU: ~3.6-5.0 GiB host RSS vs ~4.8 GiB with host GPU,
#     and avoids the NVIDIA driver OOM seen with -gpu host
#   - no snapshot, no boot animation, no audio, no camera, no metrics
#   - wrapped in a systemd user scope capped at MemoryHigh=5 GiB / MemoryMax=6 GiB,
#     CPUWeight=50, nice 10, ionice 7 so the desktop never swaps to a freeze
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" &>/dev/null && pwd)"

AVD_NAME="harmona"
RECREATE=0
HEADLESS=0
WIPE_DATA=0
USE_LIMIT=1
GPU="swiftshader"
GUEST_MEMORY=2048
GUEST_CORES=2
EXTRA_ARGS=()

MEM_HIGH="5120M"
MEM_MAX="6144M"

usage() {
  cat <<'EOF'
Usage: ./emulator.sh [options] [-- <extra emulator args>...]

Creates (on first run) a minimal AVD and launches the emulator with low-memory
settings inside a memory-capped systemd user scope.

Options:
  --avd NAME       AVD to create/use (default: harmona)
  --recreate       delete and rebuild the AVD config before launching
  --headless       run without a window (-no-window)
  --wipe-data      reset the AVD's user data on start
  --gpu MODE       swiftshader (default) | swiftshader_indirect | host | auto |
                   lavapipe | swangle
  --no-limit       do not wrap the emulator in systemd-run memory/CPU limits
  -h, --help       show this help

SDK resolution: ANDROID_HOME, ANDROID_SDK_ROOT, sdk.dir in local.properties,
then ~/Android/Sdk.
EOF
}

die() { echo "emulator.sh: $*" >&2; exit 1; }

while [[ $# -gt 0 ]]; do
  case "$1" in
    --avd)
      [[ $# -ge 2 ]] || die "--avd needs a value"
      AVD_NAME="$2"; shift 2 ;;
    --recreate) RECREATE=1; shift ;;
    --headless) HEADLESS=1; shift ;;
    --wipe-data) WIPE_DATA=1; shift ;;
    --gpu)
      [[ $# -ge 2 ]] || die "--gpu needs a value"
      GPU="$2"; shift 2 ;;
    --no-limit) USE_LIMIT=0; shift ;;
    -h|--help) usage; exit 0 ;;
    --) shift; EXTRA_ARGS+=("$@"); break ;;
    *) die "unknown option: $1 (try --help)" ;;
  esac
done

[[ "$AVD_NAME" =~ ^[A-Za-z0-9._-]+$ ]] || die "invalid AVD name: $AVD_NAME"

# --- locate the Android SDK -------------------------------------------------
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$SDK" && -f "$SCRIPT_DIR/local.properties" ]]; then
  SDK="$(sed -n 's/^sdk\.dir=//p' "$SCRIPT_DIR/local.properties" | tr -d '\r' | tail -n 1)"
  SDK="${SDK/#\~/$HOME}"
fi
if [[ -z "$SDK" && -d "$HOME/Android/Sdk" ]]; then
  SDK="$HOME/Android/Sdk"
fi
[[ -n "$SDK" && -d "$SDK" ]] || die "Android SDK not found (set ANDROID_HOME or sdk.dir in local.properties)"
EMULATOR="$SDK/emulator/emulator"
[[ -x "$EMULATOR" ]] || die "emulator binary not found: $EMULATOR (install the Android Emulator SDK package)"
[[ -r /dev/kvm && -w /dev/kvm ]] || die "/dev/kvm is not accessible; emulator acceleration is unavailable"

export ANDROID_HOME="$SDK"
export ANDROID_SDK_ROOT="$SDK"

# --- AVD home ---------------------------------------------------------------
if [[ -n "${ANDROID_AVD_HOME:-}" ]]; then
  AVD_HOME="$ANDROID_AVD_HOME"
elif [[ -n "${ANDROID_USER_HOME:-}" ]]; then
  AVD_HOME="$ANDROID_USER_HOME/avd"
else
  AVD_HOME="$HOME/.android/avd"
fi
export ANDROID_AVD_HOME="$AVD_HOME"
mkdir -p "$AVD_HOME"
AVD_DIR="$AVD_HOME/$AVD_NAME.avd"
AVD_INI="$AVD_HOME/$AVD_NAME.ini"

host_abi() {
  case "$(uname -m)" in
    x86_64|amd64) echo "x86_64" ;;
    aarch64|arm64) echo "arm64-v8a" ;;
    *) uname -m ;;
  esac
}

# Pick the lightest installed system image for this host ABI:
# default (AOSP) > google_apis > google_apis_playstore, newest API on ties.
pick_system_image() {
  local abi sp dir api_dir tag api tag_display score best_score=-1
  local api_major api_minor
  BEST_SYSDIR=""; BEST_API_DIR=""; BEST_TAG=""; BEST_TAG_DISPLAY=""; BEST_API=""
  abi="$(host_abi)"
  shopt -s nullglob
  for sp in "$SDK"/system-images/*/*/*/source.properties; do
    dir="${sp%/*}"
    [[ "${dir##*/}" == "$abi" ]] || continue
    api_dir="$(basename "$(dirname "$(dirname "$dir")")")"
    tag="$(basename "$(dirname "$dir")")"
    api="$(sed -n 's/^AndroidVersion\.ApiLevel=//p' "$sp" | tr -d '\r')"
    tag_display="$(sed -n 's/^SystemImage\.TagDisplay=//p' "$sp" | tr -d '\r')"
    [[ -n "$api" ]] || api="$api_dir"
    case "$tag" in
      default) score=300 ;;
      google_apis) score=200 ;;
      google_apis_playstore) score=100 ;;
      *) score=0 ;;
    esac
    api_major=$(awk -F. '{print $1+0}' <<<"$api")
    api_minor=$(awk -F. '{print ($2=="")?0:$2+0}' <<<"$api")
    score=$(( score * 1000000 + api_major * 100 + api_minor ))
    if (( score > best_score )); then
      best_score=$score
      BEST_SYSDIR="system-images/$api_dir/$tag/$abi/"
      BEST_API_DIR="$api_dir"
      BEST_TAG="$tag"
      BEST_TAG_DISPLAY="$tag_display"
      BEST_API="$api"
    fi
  done
  shopt -u nullglob
  [[ -n "$BEST_SYSDIR" ]] || die "no $(host_abi) system image in $SDK/system-images; install one via Android Studio SDK Manager (a non-Play 'Google APIs' or 'AOSP' image is lighter)"
}

create_avd() {
  pick_system_image
  local abi cpu_arch play="false"
  abi="$(basename "$BEST_SYSDIR")"
  case "$abi" in
    x86_64) cpu_arch="x86_64" ;;
    arm64-v8a) cpu_arch="arm64" ;;
    *) cpu_arch="$(host_abi)" ;;
  esac
  [[ "$BEST_TAG" == "google_apis_playstore" ]] && play="true"

  echo "Creating minimal AVD '$AVD_NAME' from $BEST_TAG_DISPLAY (API $BEST_API)"
  rm -rf "$AVD_DIR"
  mkdir -p "$AVD_DIR"
  cat > "$AVD_DIR/config.ini" <<EOF
AvdId=$AVD_NAME
PlayStore.enabled=$play
abi.type=$abi
avd.ini.displayname=$AVD_NAME (lite)
avd.ini.encoding=UTF-8
disk.dataPartition.size=2G
hw.accelerometer=no
hw.audioInput=no
hw.battery=yes
hw.camera.back=none
hw.camera.front=none
hw.cpu.arch=$cpu_arch
hw.cpu.ncore=$GUEST_CORES
hw.gps=no
hw.gpu.enabled=yes
hw.gpu.mode=auto
hw.keyboard=yes
hw.lcd.density=320
hw.lcd.height=1280
hw.lcd.width=720
hw.mainKeys=no
hw.ramSize=$GUEST_MEMORY
hw.sdCard=no
image.sysdir.1=$BEST_SYSDIR
tag.display=$BEST_TAG_DISPLAY
tag.id=$BEST_TAG
vm.heapSize=256
EOF
  cat > "$AVD_INI" <<EOF
avd.ini.encoding=UTF-8
path=$AVD_DIR
path.rel=avd/$AVD_NAME.avd
target=android-$BEST_API_DIR
EOF
}

if (( RECREATE )); then
  echo "Rebuilding AVD '$AVD_NAME' (user data will be deleted)"
  rm -rf "$AVD_DIR" "$AVD_INI"
fi

if [[ ! -f "$AVD_INI" || ! -f "$AVD_DIR/config.ini" ]]; then
  create_avd
else
  echo "Using existing AVD '$AVD_NAME' ($AVD_DIR); pass --recreate to reset it to minimal defaults"
fi

# --- resource preflight -----------------------------------------------------
avail_mb="$(awk '/^MemAvailable:/{print int($2/1024)}' /proc/meminfo)"
if [[ -n "$avail_mb" && "$avail_mb" -lt 6000 ]]; then
  echo "Warning: only ${avail_mb} MiB RAM available; the emulator needs ~5 GiB." >&2
  echo "         Close heavy apps, or stop build daemons: ./gradlew --stop" >&2
fi

# --- build the command ------------------------------------------------------
EMU_ARGS=(
  -avd "$AVD_NAME"
  -no-snapshot
  -no-boot-anim
  -no-audio
  -no-metrics
  -camera-back none
  -camera-front none
  -netdelay none
  -netspeed full
  -memory "$GUEST_MEMORY"
  -cores "$GUEST_CORES"
  -gpu "$GPU"
)
(( HEADLESS )) && EMU_ARGS+=(-no-window)
(( WIPE_DATA )) && EMU_ARGS+=(-wipe-data)
if (( ${#EXTRA_ARGS[@]} )); then
  EMU_ARGS+=("${EXTRA_ARGS[@]}")
fi

LIMITED=0
if (( USE_LIMIT )) && command -v systemd-run >/dev/null 2>&1; then
  if systemd-run --user --scope --quiet --collect \
      -p "MemoryHigh=$MEM_HIGH" -p "MemoryMax=$MEM_MAX" -p CPUWeight=50 \
      true 2>/dev/null; then
    LIMITED=1
  fi
fi

CMD=()
if (( LIMITED )); then
  CMD+=(systemd-run --user --scope --quiet --collect
        -p "MemoryHigh=$MEM_HIGH" -p "MemoryMax=$MEM_MAX" -p CPUWeight=50 --)
fi
command -v ionice >/dev/null 2>&1 && CMD+=(ionice -c 2 -n 7)
if command -v nice >/dev/null 2>&1; then
  CMD+=(nice -n 10)
fi
CMD+=("$EMULATOR" "${EMU_ARGS[@]}")

echo "Emulator: $EMULATOR ($("$EMULATOR" -version 2>/dev/null | sed -n '1s/.*version //p'))"
echo "AVD:      $AVD_NAME ($AVD_DIR)"
echo "Budget:   ${GUEST_CORES} cores, ${GUEST_MEMORY} MB guest RAM requested" \
     "(emulator raises to the image minimum: 4096 MB for API 37 Play Store), GPU=$GPU"
if (( LIMITED )); then
  echo "Limits:   systemd scope MemoryHigh=$MEM_HIGH MemoryMax=$MEM_MAX CPUWeight=50, nice 10, ionice 7"
else
  echo "Limits:   none (systemd-run unavailable or --no-limit); nice 10 only"
fi
echo "Stop:     close the window, or Ctrl+C (headless), or: $SDK/platform-tools/adb emu kill"
echo

exec "${CMD[@]}"
