package dev.taxilane.cli

internal val OPEN_HELP = """
  open <task id | path | branch> --herdr [--agent <name>] [--new] [--no-focus] [--json]
                              Open the worktree in Herdr with its environment and the project's agent
                              (--agent picks another of the project's agents by name), or focus its
                              workspace when Herdr already has it open;
                              --new starts another agent session in a new tab of the open workspace instead;
                              --no-focus opens it in the background, leaving the focus where it is, and only
                              reports an agent that is already running; Orca and the Herdr
                              app must be running already, as starting them would take the focus;
                              --json prints one JSON object instead of text
  open <task id | branch> --herdr [--no-focus] [--json]
                              In a multirepo folder: open every worktree of the group, each under its
                              repository's space with its environment and its project's agent
  open --herdr [--no-focus] [--json]
                              In a multirepo folder: open the multirepo's agent in a workspace of its own
  open <task id | path | branch> --orca [--agent <name>] [--new] [--no-focus] [--json]
                              Open the worktree in Orca under its repository, in a focused terminal with its
                              environment and the project's agent, or focus the terminal of its live agent;
                              starts Orca when it isn't running;
                              --new starts another agent session in a new terminal instead
  open <task id | branch> --orca [--no-focus] [--json]
                              In a multirepo folder: open every worktree of the group in Orca, each under
                              its repository with its environment and its project's agent
  open --orca [--no-focus] [--json]
                              In a multirepo folder: open the multirepo's agent in Orca's workspace for the
                              folder; a folder that isn't a Git repository must be added in Orca's app first
  open <task id | path | branch> --herdr-app [--agent <name>] [--new] [--no-focus] [--json]
                              Open the worktree in the Herdr desktop app as a focused space running the
                              project's agent with its environment, or focus its live agent; starts the
                              app when its window isn't open;
                              --new starts another agent session in a new tab of the worktree's space instead
  open <task id | branch> --herdr-app [--no-focus] [--json]
                              In a multirepo folder: open every worktree of the group, each as its own space
  open --herdr-app [--no-focus] [--json]
                              In a multirepo folder: open the multirepo's agent in a space of its own
  open <task id | path | branch> [--agent <name>] [--no-focus] [--json]
                              Without --herdr, --orca or --herdr-app: open in the runner chosen in the desktop
                              app's Settings, or the first installed of Herdr, Orca and Herdr app
""".trimIndent()
