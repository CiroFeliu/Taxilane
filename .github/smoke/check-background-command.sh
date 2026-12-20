#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 3 ]; then
  echo "Usage: check-background-command.sh <taxilane> <repository> <work folder>" >&2
  exit 2
fi

TAXILANE="$1"
REPOSITORY="$2"
WORK="$3"
PANE="smoke:p1"
CALLS="$WORK/herdr-calls.log"
OUTPUT="$WORK/session-start.log"
LOG="$HOME/.taxilane/logs/diagnostics.log"
SECONDS_TO_WAIT=30

fail() {
  echo "::error::$1" >&2
  echo "Output of the hook:" >&2
  cat "$OUTPUT" >&2
  echo "Calls to herdr:" >&2
  cat "$CALLS" >&2
  if [ -f "$LOG" ]; then
    echo "Diagnostics log:" >&2
    cat "$LOG" >&2
  fi
  exit 1
}

mkdir -p "$WORK/bin"
: > "$CALLS"
: > "$OUTPUT"
cat > "$WORK/bin/herdr" <<HERDR
#!/bin/sh
echo "\$*" >> "$CALLS"
echo '{"result":{}}'
HERDR
chmod +x "$WORK/bin/herdr"

echo "Running the SessionStart hook of $TAXILANE as inside a Herdr pane."
printf '{"session_id":"smoke-test","cwd":"%s"}' "$REPOSITORY" |
  env PATH="$WORK/bin:$PATH" HERDR_ENV=1 HERDR_PANE_ID="$PANE" "$TAXILANE" hook session-start > "$OUTPUT" 2>&1 ||
  fail "taxilane hook session-start failed."
grep -q "taxilane guide" "$OUTPUT" || fail "taxilane hook session-start didn't print the workflow rules."

for _ in $(seq "$SECONDS_TO_WAIT"); do
  if grep -q "^pane report-metadata $PANE .*--clear-display-agent" "$CALLS"; then
    echo "ok: the background command reported to Herdr"
    exit 0
  fi
  sleep 1
done
fail "The background command didn't report to Herdr in $SECONDS_TO_WAIT seconds."
