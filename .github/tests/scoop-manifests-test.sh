#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
scoop="$here/../scoop"
sha256="$(printf 'a%.0s' {1..64})"
failures=0

current="$("$scoop/render-manifest.sh" 1.2.3 "$sha256")"
legacy="$(printf '%s' "$current" | "$scoop/render-legacy-manifest.sh")"

check() {
  local name="$1" manifest="$2" condition="$3"
  if ! printf '%s' "$manifest" | jq -e "$condition" > /dev/null; then
    echo "FAIL $name"
    failures=$((failures + 1))
    return
  fi
  echo "ok   $name"
}

check "taxilane uninstalls what it added" "$current" '.pre_uninstall | join(" ") | contains("uninstall --yes")'
check "shogunai keeps the setup when uninstalled" "$legacy" 'type == "object" and has("version") and ([has("pre_uninstall", "post_uninstall", "uninstaller")] | any | not)'
check "shogunai says to migrate and how to move" "$legacy" '.notes | contains("taxilane migrate") and contains("scoop uninstall shogunai; scoop install taxilane")'

if [ "$(printf '%s' "$legacy" | jq -S 'del(.notes)' 2>/dev/null)" != "$(printf '%s' "$current" | jq -S 'del(.pre_uninstall)')" ]; then
  echo "FAIL shogunai installs the same as taxilane"
  failures=$((failures + 1))
else
  echo "ok   shogunai installs the same as taxilane"
fi

if [ "$failures" -gt 0 ]; then
  echo "$failures Scoop manifest case(s) failed"
  exit 1
fi
