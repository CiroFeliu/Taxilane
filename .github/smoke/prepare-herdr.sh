#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "Usage: prepare-herdr.sh <folder>" >&2
  exit 2
fi

mkdir -p "$1"
cat > "$1/herdr" <<'HERDR'
#!/bin/sh
echo "$*" >> "$SMOKE_HERDR_CALLS"
echo '{"result":{"agents":[]}}'
HERDR
chmod +x "$1/herdr"
