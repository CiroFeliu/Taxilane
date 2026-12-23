#!/usr/bin/env bash
set -euo pipefail

scope_result="$1"
docs_only="$2"
suite_result="$3"

if [ "$scope_result" != "success" ]; then
  echo "::error::Could not tell what the pull request changes (scope job: $scope_result)."
  exit 1
fi

if [ "$suite_result" = "success" ]; then
  echo "Every job of the test suite passed."
  exit 0
fi

if [ "$docs_only" = "true" ] && [ "$suite_result" = "skipped" ]; then
  echo "Only documentation changed: the test suite was skipped."
  exit 0
fi

echo "::error::The test suite ended $suite_result."
exit 1
