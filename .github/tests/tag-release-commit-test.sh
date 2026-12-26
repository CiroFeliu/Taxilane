#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
script="$here/../release/tag-release-commit.sh"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0

export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_SYSTEM=/dev/null
export GIT_AUTHOR_NAME=test GIT_AUTHOR_EMAIL=test@example.com
export GIT_COMMITTER_NAME=test GIT_COMMITTER_EMAIL=test@example.com
export GITHUB_REPOSITORY=owner/repository
export FAKE_ORIGIN="$work/origin.git" FAKE_LOG="$work/gh.log"

mkdir "$work/bin"
cat > "$work/bin/gh" <<'FAKE'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$FAKE_LOG"
if [ "$1 $2" != "api repos/owner/repository/git/refs" ]; then
  echo "unexpected call: gh $*" >&2
  exit 1
fi
shift 2
while [ "$#" -gt 0 ]; do
  case "$2" in
    ref=*) ref="${2#ref=}" ;;
    sha=*) sha="${2#sha=}" ;;
  esac
  shift 2
done
if git --git-dir="$FAKE_ORIGIN" show-ref --verify --quiet "$ref"; then
  echo "gh: Reference already exists (HTTP 422)" >&2
  exit 1
fi
git --git-dir="$FAKE_ORIGIN" update-ref "$ref" "$sha"
FAKE
chmod +x "$work/bin/gh"

git init --quiet --bare "$FAKE_ORIGIN"
git init --quiet "$work/checkout"
cd "$work/checkout" || exit 1
git remote add origin "$FAKE_ORIGIN"
git commit --quiet --allow-empty -m "Previous commit"
other_commit="$(git rev-parse HEAD)"
git commit --quiet --allow-empty -m "Release commit"
release_commit="$(git rev-parse HEAD)"
git push --quiet origin HEAD:refs/heads/main

fail() {
  echo "FAIL $1"
  echo "$output"
  failures=$((failures + 1))
}

reset_tags() {
  local ref
  git --git-dir="$FAKE_ORIGIN" for-each-ref --format='%(refname)' refs/tags | while read -r ref; do
    git --git-dir="$FAKE_ORIGIN" update-ref -d "$ref"
  done
  : > "$FAKE_LOG"
}

origin_tag() {
  git --git-dir="$FAKE_ORIGIN" rev-parse --verify --quiet "refs/tags/$1"
}

check() {
  local name="$1" expected_status="$2" expected_tag="$3" expected_calls="$4" status calls
  output="$(PATH="$work/bin:$PATH" "$script" 1.4.0 "$release_commit" 2>&1)"
  status=$?
  calls="$(wc -l < "$FAKE_LOG" | tr -d ' ')"
  if [ "$status" -ne "$expected_status" ]; then
    fail "$name: exit status $status, expected $expected_status"
  elif [ "$(origin_tag v1.4.0)" != "$expected_tag" ]; then
    fail "$name: v1.4.0 is '$(origin_tag v1.4.0)', expected '$expected_tag'"
  elif [ "$calls" -ne "$expected_calls" ]; then
    fail "$name: $calls call(s) to gh, expected $expected_calls"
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

reset_tags
check "first run" 0 "$release_commit" 1
: > "$FAKE_LOG"
check "run again after the tag was created" 0 "$release_commit" 0

reset_tags
git tag -a -m "Release" v1.4.0 "$release_commit"
git push --quiet origin v1.4.0
check "annotated tag on the release commit" 0 "$(git rev-parse refs/tags/v1.4.0)" 0

reset_tags
git --git-dir="$FAKE_ORIGIN" update-ref refs/tags/v1.4.0 "$other_commit"
check "tag on another commit" 1 "$other_commit" 0
check_message "the message names the tag" "v1.4.0"
check_message "the message names the tag's commit" "$other_commit"
check_message "the message names the release commit" "$release_commit"

reset_tags
git tag -f -a -m "Release" v1.4.0 "$other_commit" > /dev/null
git push --quiet origin v1.4.0
check "annotated tag on another commit" 1 "$(git rev-parse refs/tags/v1.4.0)" 0

reset_tags
git --git-dir="$FAKE_ORIGIN" update-ref refs/tags/v1.4.01 "$other_commit"
git --git-dir="$FAKE_ORIGIN" update-ref refs/tags/other/v1.4.0 "$other_commit"
git --git-dir="$FAKE_ORIGIN" update-ref refs/tags/other/refs/tags/v1.4.0 "$other_commit"
check "tags with a similar name" 0 "$release_commit" 1

reset_tags
git remote set-url origin "$work/missing.git"
check "tags that can't be read" 1 "" 0

if [ "$failures" -gt 0 ]; then
  echo "$failures release tag case(s) failed"
  exit 1
fi
