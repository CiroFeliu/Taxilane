#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
script="$here/../release/create-draft-release.sh"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0

export GITHUB_REPOSITORY=owner/repository RUNNER_TEMP="$work/temp"
export FAKE_PAGES="$work/pages" FAKE_CREATED="$work/created"
notes="$work/checkout/.github/release-notes"

mkdir -p "$work/bin" "$RUNNER_TEMP" "$FAKE_PAGES" "$notes"
cat > "$work/bin/gh" <<'FAKE'
#!/usr/bin/env bash
if [ "$1 $2" = "release create" ]; then
  printf '%s\n' "$@" > "$FAKE_CREATED"
  exit 0
fi
if [ "$1" != "api" ]; then
  echo "unexpected call: gh $*" >&2
  exit 1
fi
shift
paginate=false
filter=.
path=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    --paginate) paginate=true ;;
    --jq) filter="$2"; shift ;;
    *) path="$1" ;;
  esac
  shift
done
if [ "${path%%\?*}" != "repos/owner/repository/releases" ]; then
  echo "unexpected path: $path" >&2
  exit 1
fi
if [ ! -f "$FAKE_PAGES/1.json" ]; then
  echo "gh: Server Error (HTTP 502)" >&2
  exit 1
fi
jq -c "$filter" "$FAKE_PAGES/1.json"
if [ "$paginate" = true ] && [ -f "$FAKE_PAGES/2.json" ]; then
  jq -c "$filter" "$FAKE_PAGES/2.json"
fi
FAKE
chmod +x "$work/bin/gh"
cd "$work/checkout" || exit 1

fail() {
  echo "FAIL $1"
  echo "$output"
  failures=$((failures + 1))
}

release() {
  jq -n --arg tag "$1" --argjson draft "$2" \
    '{tag_name: $tag, draft: $draft, html_url: "https://github.com/owner/repository/releases/tag/\($tag)"}'
}

page() {
  jq -s . > "$FAKE_PAGES/$1.json"
}

run_script() {
  rm -f "$FAKE_CREATED"
  output="$(PATH="$work/bin:$PATH" "$script" 1.4.0 "v1.4.0 — A \"quoted\" title" 2>&1)"
  status=$?
}

check() {
  local name="$1" expected_status="$2" expected_created="$3" created=no
  run_script
  if [ -f "$FAKE_CREATED" ]; then
    created=yes
  fi
  if [ "$status" -ne "$expected_status" ]; then
    fail "$name: exit status $status, expected $expected_status"
  elif [ "$created" != "$expected_created" ]; then
    fail "$name: release created: $created, expected $expected_created"
  else
    echo "ok   $name"
  fi
}

check_message() {
  case "$output" in
    *"$2"*) echo "ok   $1" ;;
    *) fail "$1: the message doesn't contain '$2'" ;;
  esac
}

check_argument() {
  if grep -qxF -e "$1" "$FAKE_CREATED"; then
    echo "ok   gh receives $1"
  else
    fail "gh doesn't receive $1"
  fi
}

check_body() {
  if [ "$(cat "$RUNNER_TEMP/release-notes.md")" = "$2" ]; then
    echo "ok   $1"
  else
    output="$(cat "$RUNNER_TEMP/release-notes.md")"
    fail "$1"
  fi
}

english_body='<!-- taxilane:notes:en -->
<!-- shogunai:notes:en -->

English 100% notes

<!-- /shogunai:notes:en -->
<!-- /taxilane:notes:en -->'
spanish_body='
<details>
<summary>Español</summary>

<!-- taxilane:notes:es -->
<!-- shogunai:notes:es -->

Notas en español

<!-- /shogunai:notes:es -->
<!-- /taxilane:notes:es -->

</details>'

echo "English 100% notes" > "$notes/1.4.0.md"
echo "Notas en español" > "$notes/1.4.0.es.md"

page 1 < /dev/null
check "repository without releases" 0 yes
check_argument "v1.4.0"
check_argument "v1.4.0 — A \"quoted\" title"
check_argument "--verify-tag"
check_argument "--draft"
check_argument "$RUNNER_TEMP/release-notes.md"
check_body "notes in both languages" "$english_body
$spanish_body"

{ release v1.3.0 false; release v1.4.01 true; release other/v1.4.0 false; } | page 1
check "releases of other versions" 0 yes

rm "$notes/1.4.0.es.md"
check "notes only in English" 0 yes
check_message "the missing Spanish file is named" "::warning::.github/release-notes/1.4.0.es.md is missing"
check_body "body only in English" "$english_body"

rm "$notes/1.4.0.md"
check "no notes" 0 yes
check_message "both missing files are named" "::warning::.github/release-notes/1.4.0.md and .github/release-notes/1.4.0.es.md are missing"
check_argument "--generate-notes"

{ release v1.3.0 false; release v1.4.0 true; } | page 1
check "existing draft" 0 no
check_message "the kept draft is named" "v1.4.0"

release v1.3.0 false | page 1
release v1.4.0 true | page 2
check "existing draft on the second page" 0 no
rm "$FAKE_PAGES/2.json"

release v1.4.0 false | page 1
check "published release" 1 no
check_message "the message says it is published" "already published"

{ release v1.4.0 true; release v1.4.0 true; } | page 1
check "several drafts" 1 no
check_message "the message says how many there are" "v1.4.0 has 2 releases"

{ release v1.4.0 false; release v1.4.0 true; } | page 1
check "published release and a draft" 1 no
check_message "the message counts both" "v1.4.0 has 2 releases"

rm "$FAKE_PAGES/1.json"
check "releases that can't be read" 1 no

if [ "$failures" -gt 0 ]; then
  echo "$failures draft release case(s) failed"
  exit 1
fi
