#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
supply_chain="$here/workflow-supply-chain.sh"
sandbox="$(mktemp -d)"
trap 'rm -rf "$sandbox"' EXIT
sha=3d3c42e5aac5ba805825da76410c181273ba90b1
failures=0

check() {
  local name="$1" expected_status="$2" file="$3" content="$4" expected_output="${5:-}" output status root
  root="$(mktemp -d "$sandbox/case.XXXXXX")"
  mkdir -p "$root/.github/workflows" "$root/$(dirname "$file")"
  printf 'name: Valid\n' > "$root/.github/workflows/valid.yml"
  printf '%s\n' "$content" > "$root/$file"
  output="$("$supply_chain" "$root" 2>&1)"
  status=$?
  if [ "$status" -ne "$expected_status" ] || [[ "$output" != *"$expected_output"* ]]; then
    echo "FAIL $name: exit status $status, expected $expected_status with '$expected_output'"
    echo "$output"
    failures=$((failures + 1))
    return
  fi
  echo "ok   $name"
}

workflow=.github/workflows/a.yml

check "action by tag" 1 "$workflow" $'steps:\n  - uses: gradle/actions/setup-gradle@v6' "$workflow:2: gradle/actions/setup-gradle@v6"
check "GitHub action by tag" 1 "$workflow" '- uses: actions/checkout@v7' "$workflow:1: actions/checkout@v7"
check "action by branch" 1 "$workflow" '  uses: owner/action@main' "$workflow:1:"
check "action without a reference" 1 "$workflow" '  uses: owner/action' "$workflow:1:"
check "short commit" 1 "$workflow" '- uses: actions/checkout@3d3c42e # v7.0.1' "$workflow:1:"
check "commit without its version" 1 "$workflow" "- uses: actions/checkout@$sha" "$workflow:1:"
check "commit with another comment" 1 "$workflow" "- uses: actions/checkout@$sha # latest" "$workflow:1:"
check "tag in a .yaml workflow" 1 .github/workflows/a.yaml '- uses: actions/checkout@v7' ".github/workflows/a.yaml:1:"
check "tag in a local action" 1 .github/actions/setup/action.yml '- uses: actions/checkout@v7' ".github/actions/setup/action.yml:1:"
check "quoted tag" 1 "$workflow" '- uses: "actions/checkout@v7"' "$workflow:1:"
check "quoted key" 1 "$workflow" '- "uses": actions/checkout@v7' "$workflow:1:"
check "space before the colon" 1 "$workflow" '- uses : actions/checkout@v7' "$workflow:1:"
check "inline step" 1 "$workflow" '- { uses: actions/checkout@v7 }' "$workflow:1:"
check "Docker image" 1 "$workflow" '- uses: docker://alpine:3.22' "$workflow:1:"
check "tag before a comment with a local action" 1 "$workflow" '- uses: actions/checkout@v7 # replaces uses: ./.github/actions/a' "$workflow:1: actions/checkout@v7"
check "tag before a local action" 1 "$workflow" '[{ uses: actions/checkout@v7 }, { uses: ./.github/actions/a }]' "$workflow:1: actions/checkout@v7"
check "tag after a local action" 1 "$workflow" '[{ uses: ./.github/actions/a }, { uses: actions/checkout@v7 }]' "$workflow:1: actions/checkout@v7"
check "local action outside .github" 1 "$workflow" '- uses: ./tools/a' "$workflow:1: ./tools/a"
check "local action that leaves .github" 1 "$workflow" '- uses: ./.github/../tools/a' "$workflow:1:"
check "pinned action" 0 "$workflow" "- uses: actions/checkout@$sha # v7.0.1"
check "pinned action in a folder" 0 "$workflow" "  uses: gradle/actions/setup-gradle@$sha # v6"
check "workflow of this repository" 0 "$workflow" '  uses: ./.github/workflows/test-suite.yml'
check "Windows line endings" 0 "$workflow" "- uses: actions/checkout@$sha # v7.0.1"$'\r'

check "redirects to any protocol" 1 "$workflow" $'run: |\n  curl -sL -f -o SHA256SUMS "$URL"' "$workflow:2: curl"
check "no redirects" 1 "$workflow" $'  curl -f "$URL"' "$workflow:1: curl"
check "HTTP allowed too" 1 "$workflow" "  curl --proto '=http,https' -L \"\$URL\"" "$workflow:1: curl"
check "only the redirects restricted" 1 "$workflow" "  curl --proto-redir '=https' -L \"\$URL\"" "$workflow:1: curl"
check "command substitution" 1 "$workflow" $'  body="$(curl -L "$URL")"' "$workflow:1: body="
check "command by its path" 1 "$workflow" $'  /usr/bin/curl -L "$URL"' "$workflow:1: /usr/bin/curl"
check "Windows command" 1 "$workflow" $'  curl.exe -L "$URL"' "$workflow:1: curl.exe"
check "command that ends its line" 1 "$workflow" '  xargs curl' "$workflow:1: xargs curl"
check "several lines without the option" 1 "$workflow" $'run: |\n  curl -L \\\n    -o file \\\n    "$URL"' "$workflow:2: curl"
check "one of two commands" 1 "$workflow" "  curl --proto '=https' \"\$A\" && curl -L \"\$B\"" "$workflow:1: curl"
check "option in a comment" 1 "$workflow" "  curl -L \"\$URL\" # --proto '=https' fails here" "$workflow:1: curl"
check "option repeated on another command" 1 "$workflow" "  curl --proto '=https' --proto '=https' \"\$A\" && curl -L \"\$B\"" "$workflow:1: curl"
check "option overridden" 1 "$workflow" "  curl --proto '=https' --proto '=http,https' -L \"\$URL\"" "$workflow:1: curl"
check "redirects opened to HTTP" 1 "$workflow" "  curl --proto '=https' --proto-redir '=http' -L \"\$URL\"" "$workflow:1: curl"
check "command next to a pipe" 1 "$workflow" '  cat urls | xargs -n1 curl|jq .' "$workflow:1: cat urls"
check "PowerShell script" 1 .github/smoke/a.ps1 $'curl.exe -L "$URL"' ".github/smoke/a.ps1:1: curl.exe"
check "script" 1 .github/smoke/a.sh $'curl -L "$URL"' ".github/smoke/a.sh:1: curl"
check "HTTPS only" 0 "$workflow" "  curl -sL -f --proto '=https' --tlsv1.2 \"\$URL\""
check "HTTPS only in double quotes" 0 "$workflow" $'  curl --proto "=https" -L "$URL"'
check "HTTPS only without quotes" 0 "$workflow" $'  curl --proto =https -L "$URL"'
check "HTTPS only before a pipe" 0 "$workflow" "  curl --proto '=https' -L \"\$URL\" | jq ."
check "redirects restricted too" 0 "$workflow" "  curl --proto '=https' --proto-redir '=https' -L \"\$URL\""
check "several lines with the option" 0 "$workflow" $'run: |\n  curl -L \\\n    --proto \'=https\' \\\n    "$URL"'
check "two restricted commands" 0 "$workflow" "  curl --proto '=https' \"\$A\" && curl --proto '=https' \"\$B\""
check "another word with curl" 0 "$workflow" '  apt-get install libcurl4 curl-config'
check "script of the checks" 0 .github/tests/a.sh $'curl -L "$URL"'

mkdir "$sandbox/empty"
if "$supply_chain" "$sandbox/empty" > /dev/null 2>&1; then
  echo "FAIL no workflows: passed"
  failures=$((failures + 1))
else
  echo "ok   no workflows"
fi

if [ "$failures" -gt 0 ]; then
  echo "$failures workflow supply chain case(s) failed"
  exit 1
fi
