#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -lt 2 ]; then
  echo "Usage: open-window.sh <file the app writes> <command that starts the app...>" >&2
  exit 2
fi

REPORT="$1"
shift
LOG="$HOME/.taxilane/logs/diagnostics.log"
SECONDS_TO_OPEN=180
SECONDS_TO_QUIT=30

fail() {
  echo "::error::$1" >&2
  if [ -f "$LOG" ]; then
    echo "Diagnostics log:" >&2
    cat "$LOG" >&2
  fi
  exit 1
}

echo "Opening the window of the installed app."
"$@" &
APP=$!
for _ in $(seq "$SECONDS_TO_OPEN"); do
  if [ -s "$REPORT" ] || ! kill -0 "$APP" 2> /dev/null; then break; fi
  sleep 1
done
if [ ! -s "$REPORT" ]; then fail "The app didn't draw its window in $SECONDS_TO_OPEN seconds, or ended before."; fi
for _ in $(seq "$SECONDS_TO_QUIT"); do
  if ! kill -0 "$APP" 2> /dev/null; then break; fi
  sleep 1
done
if kill -0 "$APP" 2> /dev/null; then fail "The app drew its window but didn't quit in $SECONDS_TO_QUIT seconds."; fi
wait "$APP" || fail "The app drew its window and exited with an error."
