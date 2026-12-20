#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
verdict="$here/tests-verdict.sh"
failures=0

check() {
  local name="$1" expected_status="$2" scope="$3" docs_only="$4" suite="$5" output status
  output="$("$verdict" "$scope" "$docs_only" "$suite" 2>&1)"
  status=$?
  if [ "$status" -ne "$expected_status" ]; then
    echo "FAIL $name: exit status $status, expected $expected_status"
    echo "$output"
    failures=$((failures + 1))
    return
  fi
  echo "ok   $name"
}

check "suite passed" 0 success false success
check "documentation only" 0 success true skipped
check "suite failed" 1 success false failure
check "suite cancelled" 1 success false cancelled
check "suite skipped with code" 1 success false skipped
check "documentation only but suite failed" 1 success true failure
check "scope failed" 1 failure "" skipped
check "scope cancelled" 1 cancelled "" skipped
check "scope without an answer" 1 success "" skipped

if [ "$failures" -gt 0 ]; then
  echo "$failures tests verdict case(s) failed"
  exit 1
fi
