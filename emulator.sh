#!/usr/bin/env bash
# Starts tinydroid (Android 11 compatibility layer) for Harmona testing.
#
# Tinydroid runs Android apps in one process without a VM: Android 11 (API 30),
# arm64-v8a native libraries only, 200 MB memory budget, no Google services.
# The device screen is served at http://localhost:8080 and adb listens on 5555.
set -euo pipefail

PORT=8080
BUDGET=200
NO_ADB=0
OFFLINE=0
EXTRA_ARGS=()

usage() {
  cat <<'EOF'
Usage: ./emulator.sh [options] [-- <extra tinydroid args>...]

Starts tinydroid with the device screen at http://localhost:8080, adb enabled
on localhost:5555, network access, a 200 MB memory budget (override with
--budget MB), and no telemetry.

Options:
  --port PORT      screen page port (default: 8080; also accepts --serve)
  --no-adb         do not listen for adb
  --offline        block apps from using the network (default: --net)
  -h, --help       show this help

All other arguments are passed to tinydroid, e.g.:
  --app FILE       install an APK for this run (repeatable); APKs in
                   storage/data/app stay installed
  --share DIR      expose a host folder to apps as /sdcard/Computer
  --size WxH --dpi N --locale CC --fps N --gl gpu|cpu --budget MB
  --no-jit --safe-writes --data DIR

After it is ready:
  open http://localhost:8080        the screen (click once to enable sound)
  adb connect localhost:5555        then: adb -s localhost:5555 ...
Stop with Ctrl+C. Only one tinydroid can run per computer.
See `tinydroid --help` for the full option list.
EOF
}

die() { echo "emulator.sh: $*" >&2; exit 1; }

while [[ $# -gt 0 ]]; do
  case "$1" in
    --port|--serve)
      [[ $# -ge 2 ]] || die "$1 needs a value"
      PORT="$2"; shift 2 ;;
    --port=*|--serve=*)
      PORT="${1#*=}"; shift ;;
    --no-adb) NO_ADB=1; shift ;;
    --adb) NO_ADB=0; shift ;;
    --offline) OFFLINE=1; shift ;;
    --net) OFFLINE=0; shift ;;
    -h|--help) usage; exit 0 ;;
    --) shift; EXTRA_ARGS+=("$@"); break ;;
    *) EXTRA_ARGS+=("$1"); shift ;;
  esac
done

[[ "$PORT" =~ ^[0-9]+$ ]] && (( PORT >= 1 && PORT <= 65535 )) || die "invalid port: $PORT"

# --- locate tinydroid -------------------------------------------------------
BIN="${TINYDROID:-}"
if [[ -z "$BIN" ]]; then
  if command -v tinydroid >/dev/null 2>&1; then
    BIN="$(command -v tinydroid)"
  elif [[ -x "$HOME/.local/opt/tinydroid/tinydroid" ]]; then
    BIN="$HOME/.local/opt/tinydroid/tinydroid"
  else
    die "tinydroid not found (put it on PATH, set TINYDROID=/path/to/tinydroid, or see https://github.com/zhinea/tinydroid)"
  fi
fi
[[ -x "$BIN" ]] || die "tinydroid is not executable: $BIN"

# --- port preflight ---------------------------------------------------------
if (exec 3<>"/dev/tcp/127.0.0.1/$PORT") 2>/dev/null; then
  die "port $PORT is already in use (another tinydroid or service is running on it)"
fi

HAS_BUDGET=0
for arg in "${EXTRA_ARGS[@]}"; do
  [[ "$arg" == "--budget" || "$arg" == --budget=* ]] && HAS_BUDGET=1
done

ARGS=(--serve "$PORT" --no-stats)
if (( OFFLINE )); then ARGS+=(--offline); else ARGS+=(--net); fi
(( NO_ADB )) || ARGS+=(--adb)
(( HAS_BUDGET )) || ARGS+=(--budget "$BUDGET")
ARGS+=("${EXTRA_ARGS[@]}")

echo "Tinydroid: $BIN"
echo "Screen:    http://localhost:$PORT"
if (( NO_ADB )); then
  echo "ADB:       disabled (--no-adb)"
else
  echo "ADB:       adb connect localhost:5555   (use: adb -s localhost:5555 ...)"
fi
echo "Storage:   storage/ next to the tinydroid binary; shared storage in storage/storage/emulated/0"
echo "Stop:      Ctrl+C"
echo

exec "$BIN" "${ARGS[@]}"
