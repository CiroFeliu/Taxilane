#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
smoke="$here/../smoke"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
unset CLAUDE_CONFIG_DIR CODEX_HOME HERDR_SOCKET_PATH
export SMOKE_SECONDS_TO_WAIT=2
failures=0

check() {
  local name="$1" expected_status="$2" expected_text="$3" output status
  shift 3
  output="$("$@" 2>&1)"
  status=$?
  if [ "$status" -ne "$expected_status" ] || [[ "$output" != *"$expected_text"* ]]; then
    echo "FAIL $name: exit status $status, expected $expected_status with '$expected_text'"
    echo "$output"
    failures=$((failures + 1))
    return
  fi
  echo "ok   $name"
}

new_home() {
  export HOME="$work/$1"
  log="$HOME/.taxilane/logs/diagnostics.log"
  init_script="$HOME/.gradle/init.d/taxilane.gradle"
  mkdir -p "$HOME/.claude" "$HOME/.codex" "$HOME/.gemini" "$HOME/.gradle/init.d" "$HOME/.taxilane/logs"
  cat > "$HOME/.claude/settings.json" <<'SETTINGS'
{
  "hooks": {
    "SessionStart": [{ "hooks": [{ "command": "other-tool" }, { "command": "taxilane hook session-start" }] }],
    "Notification": [{ "hooks": [{ "command": "taxilane hook agent-state" }] }],
    "Stop": [{ "hooks": [{ "command": "taxilane hook agent-state" }] }]
  }
}
SETTINGS
  echo '<!-- taxilane:guide -->' > "$HOME/.codex/AGENTS.md"
  echo '<!-- taxilane:guide -->' > "$HOME/.gemini/GEMINI.md"
  touch "$init_script"
}

forget_items() {
  echo '{}' > "$HOME/.claude/settings.json"
  rm -rf "$HOME/.codex/AGENTS.md" "$HOME/.gemini/GEMINI.md" "$init_script" "$HOME/.taxilane"
}

run_hooks() {
  env "$@" PATH="$work/bin:$PATH" "$smoke/check-hooks.sh" "$work/repo" "$HOME/hooks"
}

code_that_runs() {
  awk '
    function mentions(text, name) { return text ~ ("(^|[^A-Za-z0-9_-])" name "([^A-Za-z0-9_-]|$)") }
    current == "" && /^function [A-Za-z-]+/ { current = $2; sub(/[^A-Za-z-].*/, "", current); bodies[current] = ""; next }
    current == "" && /^[a-z_]+\(\) \{/ { current = $1; sub(/\(.*/, "", current); bodies[current] = ""; next }
    current != "" && /^}/ { current = ""; next }
    current != "" { bodies[current] = bodies[current] $0 "\n"; next }
    { running = running $0 "\n" }
    END {
      do {
        added = 0
        for (name in bodies) if (!(name in used) && mentions(running, name)) {
          used[name] = 1
          running = running bodies[name]
          added = 1
        }
      } while (added)
      printf "%s", running
    }
  ' "$1"
}

scripts_run_by() {
  local folder="$1" pending="$2" seen=" " script names name
  while [ -n "$pending" ]; do
    script="${pending%% *}"
    pending="${pending#"$script"}"
    pending="${pending# }"
    case "$seen" in *" $script "*) continue ;; esac
    seen="$seen$script "
    names="$(code_that_runs "$folder/$script" | grep -oE '[a-z]+(-[a-z]+)*\.sh' | sort -u)"
    for name in $names; do
      if [ -f "$folder/$name" ]; then pending="${pending:+$pending }$name"; fi
    done
  done
  echo "$seen"
}

every_system_runs_every_check() {
  local folder="$1" status=0 system scripts shared
  for system in smoke-macos.sh smoke-linux.sh smoke-windows.ps1; do
    scripts="$(scripts_run_by "$folder" "$system")"
    for shared in "$folder"/check-*.sh; do
      shared="$(basename "$shared")"
      case "$scripts" in
        *" $shared "*) ;;
        *)
          echo "$system doesn't run $shared"
          status=1
          ;;
      esac
    done
  done
  return "$status"
}

mkdir -p "$work/repo"
"$smoke/prepare-herdr.sh" "$work/bin"
cat > "$work/bin/taxilane" <<'TAXILANE'
#!/usr/bin/env bash
set -euo pipefail
if [ "$1" != hook ]; then exit 2; fi
event="$(jq -r '.hook_event_name + ":" + .notification_type' | tr -d '\r')"
if [ "${FAILS_ON:-}" = "$event" ]; then exit 1; fi
case "$2 $event" in
  "session-start SessionStart:")
    if [ "${RULES_ON:-output}" = output ]; then echo "Run 'taxilane guide'"; else echo "Run 'taxilane guide'" >&2; fi
    state="--clear-display-agent"
    ;;
  "agent-state Notification:permission_prompt") state="--display-agent claude main needs you" ;;
  "agent-state Stop:") state="--display-agent claude main done" ;;
  *) exit 3 ;;
esac
if [ "${SILENT_ON:-}" != "$event" ]; then
  read -ra arguments <<< "$state"
  herdr pane report-metadata "$HERDR_PANE_ID" "${arguments[@]}" > /dev/null
fi
TAXILANE
chmod +x "$work/bin/taxilane"

new_home hooks
check "hooks that work" 0 "'done' reached Herdr" run_hooks
check "rules on standard error" 1 "workflow rules on its standard output" run_hooks RULES_ON=error
check "a hook that fails" 1 "The Stop hook failed" run_hooks FAILS_ON=Stop:
check "a state that doesn't reach Herdr" 1 "'needs you' didn't reach Herdr" run_hooks SILENT_ON=Notification:permission_prompt
echo "BACKGROUND_TASK Couldn't start 'taxilane hook herdr-state' in the background" > "$log"
check "a background failure in the log" 1 "A background command couldn't start" run_hooks
rm "$log"
echo '{}' > "$HOME/.claude/settings.json"
check "a hook that isn't installed" 1 "has no Taxilane hook for SessionStart" run_hooks

new_home window
printf '1.2.3' > "$HOME/window.txt"
check "the window of this version" 0 "drew its window" "$smoke/check-window.sh" 1.2.3 "$HOME/window.txt"
check "the window of another version" 1 "from version '1.2.3', expected '1.2.4'" "$smoke/check-window.sh" 1.2.4 "$HOME/window.txt"
check "no window" 1 "didn't write its version" "$smoke/check-window.sh" 1.2.3 "$HOME/missing.txt"
echo "UNHANDLED_ERROR boom" > "$log"
check "an unhandled error in the log" 1 "logged an unhandled error" "$smoke/check-window.sh" 1.2.3 "$HOME/window.txt"

new_home doctor
echo '{"checks":[{"id":"git","state":"passed"},{"id":"claude","state":"not_found"}]}' > "$HOME/doctor.json"
check "doctor without failed checks" 0 "no failed check" "$smoke/check-doctor.sh" "$HOME/doctor.json"
echo '{"checks":[{"id":"git","state":"passed"},{"id":"path","state":"failed"}]}' > "$HOME/doctor.json"
check "doctor with a failed check" 1 "taxilane doctor failed: path" "$smoke/check-doctor.sh" "$HOME/doctor.json"
echo '{"checks":[]}' > "$HOME/doctor.json"
check "doctor without checks" 1 "printed no checks" "$smoke/check-doctor.sh" "$HOME/doctor.json"

new_home items
check "every item installed" 0 "every item to uninstall is there" "$smoke/check-items.sh" installed "$init_script"
check "nothing removed" 1 "left the hooks" "$smoke/check-items.sh" removed "$init_script"
echo '{}' > "$HOME/.claude/settings.json"
check "hooks missing before uninstalling" 1 "The hooks aren't in" "$smoke/check-items.sh" installed "$init_script"
check "the guides left" 1 "left the guide" "$smoke/check-items.sh" removed "$init_script"
forget_items
check "every item removed" 0 "no item is left" "$smoke/check-items.sh" removed "$init_script"
mkdir -p "$HOME/.taxilane"
check "the data folder left" 1 "Uninstalling left $HOME/.taxilane" "$smoke/check-items.sh" removed "$init_script"

check "every system runs every check" 0 "" every_system_runs_every_check "$smoke"
cp -R "$smoke" "$work/smoke"
stop_running() {
  local system="$1" pattern="$2"
  grep -vE "$pattern" "$smoke/$system" > "$work/smoke/$system"
  if cmp -s "$smoke/$system" "$work/smoke/$system"; then echo "Nothing in $system matches $pattern"; fi
  every_system_runs_every_check "$work/smoke"
  local status=$?
  cp "$smoke/$system" "$work/smoke/$system"
  return "$status"
}
check "Windows without the script of the hooks" 1 "smoke-windows.ps1 doesn't run check-hooks.sh" stop_running smoke-windows.ps1 'check-hooks\.sh'
check "Windows without the calls that run the hooks" 1 "smoke-windows.ps1 doesn't run check-hooks.sh" stop_running smoke-windows.ps1 "^ +Test-Hooks '"
check "Windows without its uninstall" 1 "smoke-windows.ps1 doesn't run check-items.sh" stop_running smoke-windows.ps1 '^ +Test-Uninstall$'
check "Linux without its uninstall" 1 "smoke-linux.sh doesn't run check-items.sh" stop_running smoke-linux.sh 'run-uninstall\.sh'

if [ "$failures" -gt 0 ]; then
  echo "$failures smoke check case(s) failed"
  exit 1
fi
