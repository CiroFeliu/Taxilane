#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "Usage: install-komac.sh <folder to install komac into>" >&2
  exit 2
fi

TARGET="$1"
PIN_FILE="$(cd "$(dirname "$0")" && pwd)/komac.sha256"
PIN="$(cat "$PIN_FILE")"

if ! [[ "$PIN" =~ ^[0-9a-f]{64}\ \ (komac-([0-9]+\.[0-9]+\.[0-9]+)-x86_64-unknown-linux-gnu\.tar\.gz)$ ]]; then
  echo "$PIN_FILE must have one line: <sha256>  komac-X.Y.Z-x86_64-unknown-linux-gnu.tar.gz" >&2
  exit 1
fi
ARCHIVE="${BASH_REMATCH[1]}"
VERSION="${BASH_REMATCH[2]}"

DOWNLOADS="$(mktemp -d)"
trap 'rm -rf "$DOWNLOADS"' EXIT
curl --proto '=https' --tlsv1.2 -fsSL --retry 3 -o "$DOWNLOADS/$ARCHIVE" \
  "https://github.com/russellbanks/Komac/releases/download/v${VERSION}/${ARCHIVE}"

if ! (cd "$DOWNLOADS" && sha256sum --check --strict "$PIN_FILE"); then
  echo "The downloaded $ARCHIVE doesn't match the checksum in $PIN_FILE, so it isn't installed." >&2
  exit 1
fi

mkdir -p "$TARGET"
tar -xzf "$DOWNLOADS/$ARCHIVE" -C "$TARGET" komac
echo "Installed komac $VERSION in $TARGET"
