#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "Usage: check-window.sh <version> <file the app wrote>" >&2
  exit 2
fi

VERSION="$1"
REPORT="$2"
LOG="$HOME/.taxilane/logs/diagnostics.log"

fail() {
  echo "::error::$1" >&2
  if [ -f "$LOG" ]; then
    echo "Diagnostics log:" >&2
    cat "$LOG" >&2
  fi
  exit 1
}

if [ ! -s "$REPORT" ]; then fail "The app didn't write its version to $REPORT."; fi
SHOWN="$(cat "$REPORT")"
if [ "$SHOWN" != "$VERSION" ]; then fail "The window is from version '$SHOWN', expected '$VERSION'."; fi
if [ -f "$LOG" ] && grep -q "UNHANDLED_ERROR" "$LOG"; then fail "The app logged an unhandled error."; fi
echo "ok: the app $VERSION drew its window and quit"
