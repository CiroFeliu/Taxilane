#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
archive="komac-9.8.7-x86_64-unknown-linux-gnu.tar.gz"
failures=0

mkdir -p "$work/winget" "$work/bin" "$work/content" "$work/altered"
cp "$here/../winget/install-komac.sh" "$work/winget/"
printf '#!/bin/sh\necho genuine\n' > "$work/content/komac"
printf '#!/bin/sh\necho altered\n' > "$work/altered/komac"
chmod +x "$work/content/komac" "$work/altered/komac"
tar -czf "$work/genuine.tar.gz" -C "$work/content" komac
tar -czf "$work/altered.tar.gz" -C "$work/altered" komac
genuine_sha="$(sha256sum "$work/genuine.tar.gz" | cut -d' ' -f1)"

cat > "$work/bin/curl" <<'FAKE'
#!/usr/bin/env bash
printf '%s\n' "$@" > "$FAKE_LOG"
[ -n "$FAKE_ARCHIVE" ] || exit 22
while [ "$#" -gt 0 ]; do
  if [ "$1" = "-o" ]; then
    cp "$FAKE_ARCHIVE" "$2"
  fi
  shift
done
FAKE
chmod +x "$work/bin/curl"

check() {
  local name="$1" expected_status="$2" served="$3" pin="$4" installed="$5" output status actual=""
  rm -rf "$work/target" "$work/curl.log"
  printf '%s\n' "$pin" > "$work/winget/komac.sha256"
  output="$(FAKE_LOG="$work/curl.log" FAKE_ARCHIVE="$served" PATH="$work/bin:$PATH" \
    "$work/winget/install-komac.sh" "$work/target" 2>&1)"
  status=$?
  if [ -x "$work/target/komac" ]; then
    actual="$("$work/target/komac")"
  fi
  if [ "$status" -ne "$expected_status" ] || [ "$actual" != "$installed" ]; then
    echo "FAIL $name: exit status $status (expected $expected_status), installed '$actual' (expected '$installed')"
    echo "$output"
    failures=$((failures + 1))
    return
  fi
  echo "ok   $name"
}

check_curl_argument() {
  if grep -qxF -e "$1" "$work/curl.log"; then
    echo "ok   curl receives $1"
  else
    echo "FAIL curl doesn't receive $1"
    failures=$((failures + 1))
  fi
}

check "expected archive" 0 "$work/genuine.tar.gz" "$genuine_sha  $archive" genuine
check_curl_argument "=https"
check_curl_argument "--tlsv1.2"
check_curl_argument "https://github.com/russellbanks/Komac/releases/download/v9.8.7/$archive"
check "altered archive" 1 "$work/altered.tar.gz" "$genuine_sha  $archive" ""
check "failed download" 22 "" "$genuine_sha  $archive" ""
check "pin without checksum" 1 "$work/genuine.tar.gz" "$archive" ""
check "pin with a short checksum" 1 "$work/genuine.tar.gz" "${genuine_sha:0:40}  $archive" ""
check "pin of another platform" 1 "$work/genuine.tar.gz" "$genuine_sha  komac-9.8.7-aarch64-apple-darwin.tar.gz" ""
check "empty pin" 1 "$work/genuine.tar.gz" "" ""

"$work/winget/install-komac.sh" > /dev/null 2>&1
status=$?
if [ "$status" -ne 2 ]; then
  echo "FAIL missing folder: exit status $status, expected 2"
  failures=$((failures + 1))
else
  echo "ok   missing folder"
fi

if [ "$failures" -gt 0 ]; then
  echo "$failures install-komac case(s) failed"
  exit 1
fi
