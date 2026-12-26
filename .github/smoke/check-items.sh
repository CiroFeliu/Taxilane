#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 2 ] || { [ "$1" != installed ] && [ "$1" != removed ]; }; then
  echo "Usage: check-items.sh <installed|removed> <Gradle init script>" >&2
  exit 2
fi

EXPECTED="$1"
INIT_SCRIPT="$2"
SETTINGS="${CLAUDE_CONFIG_DIR:-$HOME/.claude}/settings.json"
CODEX="${CODEX_HOME:-$HOME/.codex}/AGENTS.md"
GEMINI="$HOME/.gemini/GEMINI.md"

fail() {
  echo "::error::$1" >&2
  exit 1
}

if [ "$EXPECTED" = installed ]; then
  grep -q 'taxilane hook' "$SETTINGS" || fail "The hooks aren't in $SETTINGS."
  grep -q 'taxilane:guide' "$CODEX" || fail "The guide isn't in $CODEX."
  grep -q 'taxilane:guide' "$GEMINI" || fail "The guide isn't in $GEMINI."
  [ -e "$INIT_SCRIPT" ] || fail "The Gradle init script isn't at '$INIT_SCRIPT'."
  echo "ok: every item to uninstall is there"
  exit 0
fi

if grep -q 'taxilane hook' "$SETTINGS" 2> /dev/null; then fail "Uninstalling left the hooks in $SETTINGS."; fi
if grep -q 'taxilane:guide' "$CODEX" 2> /dev/null; then fail "Uninstalling left the guide in $CODEX."; fi
if grep -q 'taxilane:guide' "$GEMINI" 2> /dev/null; then fail "Uninstalling left the guide in $GEMINI."; fi
if [ -e "$INIT_SCRIPT" ]; then fail "Uninstalling left $INIT_SCRIPT."; fi
if [ -e "$HOME/.taxilane" ]; then fail "Uninstalling left $HOME/.taxilane: $(ls -AR "$HOME/.taxilane")"; fi
echo "ok: no item is left"
