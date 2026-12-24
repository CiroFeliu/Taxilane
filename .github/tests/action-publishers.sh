#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "Usage: action-publishers.sh <repository root>" >&2
  exit 2
fi

cd "$1"
ACCEPTED='^((actions|gradle)/|\./\.github/(workflows|actions)/)'
USES="(^|[[:space:]{,[])[\"']?uses[\"']?[[:space:]]*:[[:space:]]*[\"']?([^][:space:]\"',{}]*)(.*)$"
EXPLICIT_KEY="\\?[[:space:]]+[\"']?uses"
ESCAPED_LETTER='\\(x|u00|U000000)(75|73|65)'
VIOLATIONS=0

report() {
  echo "$1"
  VIOLATIONS=$((VIOLATIONS + 1))
}

check_line() {
  local place="$1" rest="$2" reference
  if [[ "$rest" =~ $EXPLICIT_KEY || "$rest" =~ $ESCAPED_LETTER ]]; then
    report "$place: write it as a plain 'uses: <action>'"
  fi
  while [[ "$rest" =~ $USES ]]; do
    reference="${BASH_REMATCH[2]}"
    rest="${BASH_REMATCH[3]}"
    if ! [[ "$reference" =~ $ACCEPTED ]] || [[ "$reference" == *..* ]]; then
      report "$place: ${reference:-reference not on the same line}"
    fi
  done
}

FOLDERS=(.github/workflows)
if [ -d .github/actions ]; then
  FOLDERS+=(.github/actions)
fi
FILES="$(find "${FOLDERS[@]}" -type f \( -name '*.yml' -o -name '*.yaml' \) | sort)"
if [ -z "$FILES" ]; then
  echo "No workflows found in $1" >&2
  exit 1
fi

while IFS= read -r FILE; do
  NUMBER=0
  while IFS= read -r LINE || [ -n "$LINE" ]; do
    NUMBER=$((NUMBER + 1))
    check_line "$FILE:$NUMBER" "$LINE"
  done < "$FILE"
done <<< "$FILES"

if [ "$VIOLATIONS" -gt 0 ]; then
  echo "$VIOLATIONS reference(s) to actions that aren't from actions/* or gradle/*: pinning them doesn't pin what they run inside (docs/process/release.md, Pinned actions)." >&2
  exit 1
fi
echo "Every action is from actions/*, gradle/* or this repository"
