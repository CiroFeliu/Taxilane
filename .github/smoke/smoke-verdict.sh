#!/usr/bin/env bash
set -euo pipefail

jobs_file="$1"
cask_arm64="Smoke test / Homebrew Cask on macOS Apple Silicon"

smoke_jobs="$(jq '[.[] | select(.name | startswith("Smoke test / "))]' "$jobs_file")"
if [ "$(jq 'length' <<<"$smoke_jobs")" -eq 0 ]; then
  echo "::error::No smoke test job found in this run."
  exit 1
fi

not_passed="$(jq '[.[] | select(.conclusion != "success")]' <<<"$smoke_jobs")"
if [ "$(jq 'length' <<<"$not_passed")" -eq 0 ]; then
  echo "Every smoke test job passed."
  exit 0
fi

blocking="$(jq --arg cask "$cask_arm64" '[.[] | select(
  (.name == $cask and .conclusion == "cancelled" and ((.runner_name // "") == "")) | not
)]' <<<"$not_passed")"

if [ "$(jq 'length' <<<"$blocking")" -gt 0 ]; then
  jq -r '.[] | "::error::\(.name) ended \(.conclusion // "without a conclusion")" + (if (.runner_name // "") == "" then " without a runner." else "." end)' <<<"$blocking"
  exit 1
fi

echo "::warning::The Homebrew Cask wasn't smoke tested on macOS Apple Silicon: GitHub gave its job no runner. Every other smoke test passed."
