#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "Usage: check-doctor.sh <output of taxilane doctor --json>" >&2
  exit 2
fi

DOCTOR="$1"
FAILED="$(jq -r 'if (.checks | length) == 0 then "no checks" else .checks[] | select(.state == "failed") | .id end' "$DOCTOR")"
if [ -n "$FAILED" ]; then
  echo "::error::taxilane doctor failed: $(echo "$FAILED" | paste -sd ' ' -)" >&2
  cat "$DOCTOR" >&2
  exit 1
fi
echo "ok: taxilane doctor has no failed check"
jq -r '.checks[] | "    \(.state) \(.id)"' "$DOCTOR"
