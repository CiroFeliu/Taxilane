#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "Usage: run-uninstall.sh <taxilane> <app executable>" >&2
  exit 2
fi

SCRIPTS="$(cd "$(dirname "$0")" && pwd)"
TAXILANE="$1"
APP="$2"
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
"$SCRIPTS/check-items.sh" installed "$INIT_SCRIPT"

echo "Running taxilane uninstall --yes."
"$TAXILANE" uninstall --yes || fail "taxilane uninstall --yes failed."
if [ -e "$TAXILANE" ] || [ -L "$TAXILANE" ]; then fail "Uninstalling left $TAXILANE."; fi
"$SCRIPTS/check-items.sh" removed "$INIT_SCRIPT"
AGAIN="$("$APP" uninstall --yes)" || fail "Uninstalling again failed: $AGAIN"
case "$AGAIN" in
  *"Nothing to remove"*) ;;
  *) fail "Uninstalling again found something to remove: $AGAIN" ;;
esac
echo "ok: taxilane uninstall left nothing"
