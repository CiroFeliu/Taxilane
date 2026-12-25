#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 3 ]; then
  echo "Usage: check-hooks.sh <taxilane> <repository> <work folder>" >&2
  exit 2
fi

TAXILANE="$1"
REPOSITORY="$2"
WORK="$3"
PANE="smoke:p1"
CALLS="$WORK/herdr-calls.log"
OUTPUT="$WORK/hook.log"
LOG="$HOME/.taxilane/logs/diagnostics.log"
SETTINGS="${CLAUDE_CONFIG_DIR:-$HOME/.claude}/settings.json"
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
echo '{"result":{"agents":[]}}'
HERDR
chmod +x "$WORK/bin/herdr"

run_hook() {
  local event="$1" type="$2" command
  command="$(jq -r --arg event "$event" '[.hooks[$event][]?.hooks[]?.command | select(startswith("taxilane hook "))] | first // ""' "$SETTINGS")"
  if [ -z "$command" ]; then fail "$SETTINGS has no Taxilane hook for $event."; fi
  echo "Running the $event hook as Claude Code does inside a Herdr pane: $command"
  jq -nc --arg event "$event" --arg type "$type" --arg cwd "$REPOSITORY" \
    '{session_id: "smoke-test", cwd: $cwd, hook_event_name: $event, notification_type: $type}' |
    env PATH="$WORK/bin:$(dirname "$TAXILANE"):$PATH" HERDR_ENV=1 HERDR_PANE_ID="$PANE" sh -c "$command" > "$OUTPUT" 2>&1 ||
    fail "The $event hook failed: $command"
}

expect_herdr_call() {
  local pattern="$1" meaning="$2"
  for _ in $(seq "$SECONDS_TO_WAIT"); do
    if grep -qE "^pane report-metadata $PANE .*$pattern" "$CALLS"; then
      echo "ok: $meaning reached Herdr"
      return
    fi
    sleep 1
  done
  fail "$meaning didn't reach Herdr in $SECONDS_TO_WAIT seconds."
}

run_hook SessionStart ""
grep -q "taxilane guide" "$OUTPUT" || fail "The SessionStart hook didn't print the workflow rules."
expect_herdr_call "--clear-display-agent" "the start of the session"
run_hook Notification permission_prompt
expect_herdr_call "--display-agent claude [^ ]+ needs you( |$)" "'needs you'"
run_hook Stop ""
expect_herdr_call "--display-agent claude [^ ]+ done( |$)" "'done'"
