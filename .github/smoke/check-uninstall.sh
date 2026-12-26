#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "Usage: check-uninstall.sh <taxilane> <app executable>" >&2
  exit 2
fi

TAXILANE="$1"
APP="$2"
SETTINGS="${CLAUDE_CONFIG_DIR:-$HOME/.claude}/settings.json"
CODEX="${CODEX_HOME:-$HOME/.codex}/AGENTS.md"
GEMINI="$HOME/.gemini/GEMINI.md"
SECONDS_TO_WAIT=60

fail() {
  echo "::error::$1" >&2
  exit 1
}

for _ in $(seq "$SECONDS_TO_WAIT"); do
  if ! pgrep -f 'hook (notify-pending|herdr-state)' > /dev/null; then break; fi
  sleep 1
done
if pgrep -fl 'hook (notify-pending|herdr-state)'; then fail "A background command of the hooks is still running."; fi

echo "Installing the agents' guides and the Gradle init script, so every item is there to remove."
"$TAXILANE" guide install --agent codex --yes
"$TAXILANE" guide install --agent gemini --yes
INIT_SCRIPT="$("$TAXILANE" simulator gradle-init install --yes | sed -n 's/^Installed //p')"
grep -q 'taxilane:guide' "$CODEX" || fail "The guide isn't in $CODEX."
grep -q 'taxilane:guide' "$GEMINI" || fail "The guide isn't in $GEMINI."
[ -e "$INIT_SCRIPT" ] || fail "The Gradle init script isn't at '$INIT_SCRIPT'."
grep -q 'taxilane hook' "$SETTINGS" || fail "The hooks aren't in $SETTINGS."

echo "Running taxilane uninstall --yes."
"$TAXILANE" uninstall --yes || fail "taxilane uninstall --yes failed."
if grep -q 'taxilane hook' "$SETTINGS" 2> /dev/null; then fail "Uninstalling left the hooks in $SETTINGS."; fi
if grep -q 'taxilane:guide' "$CODEX" 2> /dev/null; then fail "Uninstalling left the guide in $CODEX."; fi
if grep -q 'taxilane:guide' "$GEMINI" 2> /dev/null; then fail "Uninstalling left the guide in $GEMINI."; fi
if [ -e "$INIT_SCRIPT" ]; then fail "Uninstalling left $INIT_SCRIPT."; fi
if [ -e "$TAXILANE" ] || [ -L "$TAXILANE" ]; then fail "Uninstalling left $TAXILANE."; fi
if [ -e "$HOME/.taxilane" ]; then fail "Uninstalling left $HOME/.taxilane: $(ls -AR "$HOME/.taxilane")"; fi
AGAIN="$("$APP" uninstall --yes)" || fail "Uninstalling again failed: $AGAIN"
case "$AGAIN" in
  *"Nothing to remove"*) ;;
  *) fail "Uninstalling again found something to remove: $AGAIN" ;;
esac
echo "ok: taxilane uninstall left nothing"
