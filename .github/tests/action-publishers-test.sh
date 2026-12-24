#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
sha="b7370d4d152efdce803a26cc6ca9eee58cb2ad54"
failures=0

check() {
  local name="$1" expected_status="$2" file="$3" content="$4" expected_text="$5" output status
  rm -rf "$work/repo"
  mkdir -p "$work/repo/.github/workflows" "$(dirname "$work/repo/$file")"
  printf 'jobs:\n' > "$work/repo/.github/workflows/base.yml"
  printf '%s\n' "$content" > "$work/repo/$file"
  output="$("$here/action-publishers.sh" "$work/repo" 2>&1)"
  status=$?
  if [ "$status" -ne "$expected_status" ] || [[ "$output" != *"$expected_text"* ]]; then
    echo "FAIL $name: exit status $status (expected $expected_status), expected text '$expected_text'"
    echo "$output"
    failures=$((failures + 1))
    return
  fi
  echo "ok   $name"
}

workflow=".github/workflows/a.yml"
check "actions" 0 "$workflow" "      - uses: actions/checkout@v7" ""
check "gradle" 0 "$workflow" "      - uses: gradle/actions/setup-gradle@$sha # v6.5.0" ""
check "workflow of this repository" 0 "$workflow" "    uses: ./.github/workflows/test-suite.yml" ""
check "quoted" 0 "$workflow" "        uses: \"actions/checkout@v7\"" ""
check "no actions" 0 "$workflow" "      - run: make" ""
check "text that contains uses" 0 "$workflow" "      - run: echo reuses: nothing" ""
check "another publisher by SHA" 1 "$workflow" $'steps:\n  - uses: vedantmgoyal9/winget-releaser@'"$sha" \
  "$workflow:2: vedantmgoyal9/winget-releaser@$sha"
check "another publisher by tag" 1 "$workflow" "        uses: softprops/action-gh-release@v3" "softprops/action-gh-release@v3"
check "another publisher quoted" 1 "$workflow" "      - uses: 'someone/thing@v1'" "someone/thing@v1"
check "quoted key" 1 "$workflow" "      - \"uses\": someone/thing@v1" "someone/thing@v1"
check "inline step" 1 "$workflow" "      - { name: x, uses: someone/thing@v1 }" "someone/thing@v1"
check "publisher that starts like an accepted one" 1 "$workflow" "      - uses: actions-rs/toolchain@v1" "actions-rs/toolchain@v1"
check "Docker image" 1 "$workflow" "      - uses: docker://alpine:3" "docker://alpine:3"
check "action on the next line" 1 "$workflow" $'      - uses:\n          someone/thing@v1' "$workflow:1:"
check "local action outside .github" 1 "$workflow" "      - uses: ./tools/action" "./tools/action"
check "two steps on one line" 1 "$workflow" "    steps: [{uses: actions/checkout@v7}, {uses: someone/thing@v1}]" "$workflow:1: someone/thing@v1"
check "step in a list without braces" 1 "$workflow" "    steps: [uses: someone/thing@v1]" "someone/thing@v1"
check "explicit key" 1 "$workflow" $'      - ? uses\n        : someone/thing@v1' "$workflow:1:"
check "escaped key" 1 "$workflow" '      - "\u0075ses": someone/thing@v1' "$workflow:1:"
check "path that leaves .github" 1 "$workflow" "      - uses: ./.github/../tools/action" "./.github/../tools/action"
check "folder of .github that isn't read" 1 "$workflow" "      - uses: ./.github/winget/x" "./.github/winget/x"
check "local action that is read" 0 "$workflow" "      - uses: ./.github/actions/x" ""
check "yaml extension" 1 ".github/workflows/b.yaml" "      - uses: someone/thing@v1" "b.yaml:1:"
check "action of this repository" 1 ".github/actions/x/action.yml" "    - uses: someone/thing@v1" "action.yml:1:"

mkdir -p "$work/empty/.github/workflows"
output="$("$here/action-publishers.sh" "$work/empty" 2>&1)"
status=$?
if [ "$status" -ne 1 ] || [[ "$output" != *"No workflows found"* ]]; then
  echo "FAIL folder without workflows: exit status $status, expected 1"
  echo "$output"
  failures=$((failures + 1))
else
  echo "ok   folder without workflows"
fi

if [ "$failures" -gt 0 ]; then
  echo "$failures action-publishers case(s) failed"
  exit 1
fi
