#!/usr/bin/env bash
set -euo pipefail

cd "${1:-.}"

if [ ! -d .github/workflows ]; then
  echo "There is no .github/workflows in $PWD"
  exit 1
fi

unpinned_actions() {
  find .github -type f \( -name '*.yml' -o -name '*.yaml' \) -exec awk '
    function accepted(reference) {
      if (reference ~ /^\.\/\.github\// && reference !~ /\.\./) return 1
      if (!sub(/^[[:alnum:]_.-]+\/[[:alnum:]_.\/-]+@/, "", reference)) return 0
      return reference ~ /^[0-9a-f]+ # v[0-9][0-9.]*$/ && index(reference, " ") == 41
    }
    {
      sub(/\r$/, "")
      rest = $0
      while (match(rest, /(^|[^[:alnum:]_-])["\047]?uses["\047]?[[:space:]]*:([[:space:]]+|$)/)) {
        rest = substr(rest, RSTART + RLENGTH)
        if (!accepted(rest)) {
          print FILENAME ":" FNR ": " rest
          next
        }
      }
    }
  ' {} +
}

unrestricted_downloads() {
  find .github -type f \( -name '*.yml' -o -name '*.yaml' -o -name '*.sh' -o -name '*.ps1' \) ! -path '.github/tests/*' -exec awk '
    function count(pattern, text) {
      return gsub(pattern, "", text)
    }
    function restricted(command, options, only_https) {
      options = command
      sub(/(^|[[:space:]])#.*$/, "", options)
      only_https = "[[:space:]]+(=https|\"=https\"|\047=https\047)([[:space:])]|$)"
      if (count("--proto(-redir)?[[:space:]]", options) != count("--proto(-redir)?" only_https, options)) return 0
      return count("(^|[^[:alnum:]_.-])curl(\\.exe)?([^[:alnum:]_.-]|$)", command) <= count("--proto" only_https, options)
    }
    function judge(line, commands, total, i) {
      total = split(line, commands, /;|&&|\|/)
      for (i = 1; i <= total; i++) {
        if (!restricted(commands[i])) {
          sub(/^[[:space:]]+/, "", line)
          print file ":" start ": " line
          return
        }
      }
    }
    FNR == 1 {
      if (joined != "") judge(joined)
      joined = ""
    }
    {
      sub(/\r$/, "")
      if (joined == "") {
        start = FNR
        file = FILENAME
      }
      joined = joined $0
      if (sub(/\\$/, " ", joined)) next
      judge(joined)
      joined = ""
    }
    END { if (joined != "") judge(joined) }
  ' {} +
}

status=0

actions="$(unpinned_actions)"
if [ -n "$actions" ]; then
  echo "Actions must be pinned to a full commit SHA with their version, as in owner/action@<sha> # v1.2.3:"
  echo "$actions"
  status=1
fi

downloads="$(unrestricted_downloads)"
if [ -n "$downloads" ]; then
  echo "Every curl must only accept HTTPS, with --proto '=https':"
  echo "$downloads"
  status=1
fi

exit "$status"
