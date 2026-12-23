#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "Usage: check-doctor.sh <output of taxilane doctor --json>" >&2
  exit 2
fi

DOCTOR="$1"
if ! jq -es 'length == 1 and (.[0].checks | length > 0)' "$DOCTOR" > /dev/null; then
  echo "::error::taxilane doctor --json printed no checks." >&2
  cat "$DOCTOR" >&2
  exit 1
fi
FAILED="$(jq -r '.checks[] | select(.state == "failed") | .id' "$DOCTOR")"
if [ -n "$FAILED" ]; then
  echo "::error::taxilane doctor failed: $(echo "$FAILED" | paste -sd ' ' -)" >&2
  cat "$DOCTOR" >&2
  exit 1
fi
echo "ok: taxilane doctor has no failed check"
jq -r '.checks[] | "    \(.state) \(.id)"' "$DOCTOR"
