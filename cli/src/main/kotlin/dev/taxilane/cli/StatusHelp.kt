package dev.taxilane.cli

internal val STATUS_HELP = """
  status [--json] [<path>]    List the repository's worktrees with their state; in a multirepo folder, its
                              groups (the same branch in several repositories) and the ungrouped worktrees;
                              with a path, the repository or multirepo folder containing it
  status --all [--json]       Every registered project, read in one run from any directory
  status --watch --json [--all | <path>] [--interval <seconds>]
                              Keep running and print one JSON line per repository whenever its status
                              changes, checking every 5 seconds by default; in a multirepo folder, one
                              line with all its groups
""".trimIndent()
