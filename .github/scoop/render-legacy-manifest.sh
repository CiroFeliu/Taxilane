#!/usr/bin/env bash
set -euo pipefail

NOTE="ShogunAi is now Taxilane. Run taxilane migrate, then move to the new manifest with: scoop uninstall shogunai; scoop install taxilane"

jq --arg note "$NOTE" 'del(.pre_uninstall) + {notes: $note}'
