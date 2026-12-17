#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
verdict="$here/smoke-verdict.sh"
fixtures="$here/fixtures/verdict"
warning="::warning::The Homebrew Cask wasn't smoke tested on macOS Apple Silicon"
failures=0

check() {
  local fixture="$1" expected_status="$2" expected_warning="$3" output status
  output="$("$verdict" "$fixtures/$fixture.json" 2>&1)"
  status=$?
  if [ "$status" -ne "$expected_status" ]; then
    echo "FAIL $fixture: exit status $status, expected $expected_status"
    echo "$output"
    failures=$((failures + 1))
    return
  fi
  if [ "$expected_warning" = "warns" ] && [[ "$output" != *"$warning"* ]]; then
    echo "FAIL $fixture: no warning about the Apple Silicon Cask"
    echo "$output"
    failures=$((failures + 1))
    return
  fi
  if [ "$expected_warning" = "quiet" ] && [[ "$output" == *"$warning"* ]]; then
    echo "FAIL $fixture: unexpected warning about the Apple Silicon Cask"
    echo "$output"
    failures=$((failures + 1))
    return
  fi
  echo "ok   $fixture"
}

check all-passed 0 quiet
check arm64-cask-no-runner 0 warns
check arm64-cask-cancelled-on-runner 1 quiet
check arm64-cask-failed 1 quiet
check other-job-no-runner 1 quiet
check arm64-cask-no-runner-and-other-failed 1 quiet
check no-smoke-jobs 1 quiet

if [ "$failures" -gt 0 ]; then
  echo "$failures smoke verdict case(s) failed"
  exit 1
fi
