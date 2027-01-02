# Uso con agentes

Cada vez más agentes de IA crean sus propios worktrees. Estas recetas hacen que los worktrees que crean queden listos para compilar, con los archivos que tu repositorio declara en `.taxilane.json` (y `.worktreeinclude`) y los archivos locales de tu proyecto, y que sigan visibles y se puedan limpiar desde Taxilane. Todas necesitan el [comando `taxilane`](guide/cli.md) en el `PATH` (ver [Instalación](guide/installation.md#el-comando-taxilane)).

## Entorno por worktree

Un worktree aísla ficheros, no puertos. Cuando el repositorio declara variables en `.taxilane.json`, cada worktree recibe sus propios valores:

```json
{
  "env": {
    "PORT": "${port}",
    "API_URL": "http://localhost:${port:api}",
    "APP_SUFFIX": "-${worktree}"
  },
  "envFile": ".env.taxilane"
}
```

- `${port}` reserva un puerto para esa variable y `${port:<clave>}` uno compartido por todas las variables que usan la clave. Los puertos empiezan en 20000, no se repiten entre los worktrees del repositorio, están libres al reservarse y no cambian después. Se guardan en la carpeta que Git tiene para el worktree, así que al eliminarlo se liberan.
- `${worktree}` es el nombre de la carpeta del worktree; `$$` es un `$` literal.
- `taxilane env` imprime las variables del worktree actual como líneas `export` (`--format dotenv` o `json` para otras herramientas), así que `eval "$(taxilane env)"` las define en una shell.
- `envFile` (opcional) se escribe en cada worktree al crearlo o provisionarlo, en formato dotenv, para las herramientas que leen uno. Nunca se escribe sobre un fichero que Git versiona, así que añádelo a `.gitignore`.

En repositorios Android, `"providers": { "emulator": {} }` añade `ANDROID_SERIAL=emulator-<puerto>` al entorno de cada worktree, así que `./gradlew installDebug`, `connectedAndroidTest` y los comandos `adb` sin más solo usan el emulador de ese worktree. El servidor de adb sí es compartido por todos los worktrees, así que un agente nunca debe reiniciarlo (`adb kill-server`) ni forzar un dispositivo con `-s`, `-e` o `-d`; el hook `SessionStart` se lo dice a Claude. Los agentes lo arrancan con `taxilane emulator start` (espera a que el emulador termine de arrancar); los ajustes de AVD y ventana están en [Providers › Emulador de Android](guide/providers.md#emulador-de-android). Del mismo modo, `"providers": { "ios-simulator": {} }` da a cada worktree su propio simulador de iOS e `IOS_SIMULATOR_UDID`; los agentes lo arrancan con `taxilane simulator start` y compilan con `xcodebuild -destination "id=$IOS_SIMULATOR_UDID"`, y los tests KMP lo usan cuando el script de build (o el init script de la máquina) lo pasa a `device` ([Providers › Tests de KMP](guide/providers.md#tests-de-kmp)). En macOS, `"providers": { "desktop-app": { "module": ":desktopApp" } }` permite a los agentes comprobar una app de Compose Desktop sin computer use: `taxilane headless start` ejecuta oculta la app del worktree, el servidor MCP de Compose Hot Reload la maneja y `taxilane headless capture` la muestra ([Comprobar una app de escritorio en segundo plano](guide/headless-app.md)). Lo que aún necesita el escritorio real se maneja con computer use de agente en agente: en cualquier repositorio, el agente pide antes el turno del escritorio de la máquina con `taxilane desktop acquire --wait` y lo devuelve con `taxilane desktop release` ([`desktop`](guide/cli.md#desktop)). Cuando una tarea necesita hardware real o un modelo concreto, un agente de un repositorio con el provider del emulador o del simulador de iOS toma prestado uno de los teléfonos o tabletas conectados a la máquina con `taxilane device acquire` (`--wait` en segundo plano cuando no hay ninguno libre), pasa `TAXILANE_ANDROID_DEVICE_SERIAL` o `TAXILANE_IOS_DEVICE_UDID` a sus herramientas de forma explícita y lo devuelve con `taxilane device release`; los dispositivos conectados están prestados a los agentes hasta que los retiras ([Providers › Dispositivos físicos](guide/providers.md#dispositivos-fisicos)).

En repositorios Gradle, los ajustes del provider de Gradle (`"providers": { "gradle": { "daemonMaxHeap": "2g", "idleTimeoutMinutes": 30 } }`) añaden el mismo `GRADLE_OPTS` al entorno de cada worktree, así que los daemons que arrancan las builds de los agentes usan ese heap y ese timeout de inactividad en vez de los de `gradle.properties`, y se pueden compartir entre worktrees. Sustituye un `GRADLE_OPTS` que ya tuviera la shell y no llega a las builds lanzadas desde un IDE ([Providers › Memoria y vida de los daemons por worktree](guide/providers.md#memoria-y-vida-de-los-daemons-por-worktree)).

En repositorios Xcode, `"providers": { "xcode": { "compilationCache": true } }` añade `XCODE_XCCONFIG_FILE` al entorno de cada worktree, apuntando a un `.xcconfig` de máquina que activa la caché de compilación con prefix mapping, así que el primer `xcodebuild` de un agente en un worktree nuevo reutiliza lo que otros worktrees ya compilaron. Sustituye un `XCODE_XCCONFIG_FILE` que ya tuviera la shell, no llega a Xcode abierto desde el Dock y no ayuda a los paquetes Swift. Con `"cocoaPods": true`, un worktree nuevo recibe clonados los pods de CocoaPods del repositorio base cuando su `Podfile.lock` coincide, y `taxilane new` (también para un grupo multirepo), `taxilane provision` y la app de escritorio nombran, con el mismo aviso, las carpetas que aún necesitan `pod install`. Los agentes pueden consultar los DerivedData con `taxilane xcode` y borrar las carpetas huérfanas con `taxilane xcode clean` ([Providers › Xcode](guide/providers.md#xcode)).

En repositorios Flutter, `"providers": { "flutter": {} }` ejecuta `flutter pub get` (`fvm flutter pub get` con `.fvmrc`) en cada worktree nuevo o provisionado, para que compile a la primera. Flutter no lee `ANDROID_SERIAL`, así que el hook `SessionStart` le dice a Claude que arranque antes el dispositivo del worktree y lo pase siempre con `flutter run -d "$ANDROID_SERIAL"` o `-d "$IOS_SIMULATOR_UDID"`, y que nunca lance emuladores con `flutter emulators --launch` ([Providers › Flutter](guide/providers.md#flutter)).

Cuando el CLI `android` de Google está instalado, el hook `SessionStart` de un repositorio con el provider de emulador le dice a Claude que pase `--device "$ANDROID_SERIAL"` a `android` (`taxilane guide resources` nombra `run`, `install`, `layout`, `screen` e `input`), que nunca arranque ni pare emuladores con `android emulator` y que pase `--no-metrics` salvo que hayas activado sus métricas. Taxilane nunca ejecuta `android init` ([Providers › El CLI de Android de Google](guide/providers.md#el-cli-de-android-de-google)).

Cuando [agent-device](https://github.com/callstack/agent-device) está instalado, el hook `SessionStart` de un repositorio con el provider de emulador o de simulador de iOS le dice a Claude que pase `--serial "$ANDROID_SERIAL"` o `--udid "$IOS_SIMULATOR_UDID"` a `agent-device open` y que nunca arranque ni pare dispositivos con él ([Providers › Manejar dispositivos con agent-device](guide/providers.md#manejar-dispositivos-con-agent-device)).

Las recetas de abajo muestran cómo recibe cada agente estas variables.

## Aprobar un repositorio

Los hooks de agentes y el plugin de Herdr no pueden preguntarte nada, así que nunca ejecutan los comandos `hooks.postCreate` de un repositorio, ni entregan las variables que declara en `env` ni escriben su `envFile`, hasta que los hayas aprobado en este equipo: provisionan el worktree, los omiten e imprimen una nota por la salida de error que nombra `taxilane trust`. Ejecútalo una vez en cada repositorio de confianza:

```bash
taxilane trust        # muestra los comandos, las variables y el archivo de entorno, y pregunta
taxilane trust --yes  # aprueba sin preguntar
```

Después los hooks los ejecutan y entregan, hasta que cambien los comandos o las variables del repositorio; entonces vuelves a aprobar. Detalles: [Aprobar un repositorio](guide/configuration.md#aprobar-un-repositorio).

## Claude Code

El hook `WorktreeCreate` de Claude Code **sustituye** su propia creación de worktrees para `claude --worktree`, `EnterWorktree`, los subagentes con `isolation: "worktree"` y las sesiones en segundo plano. Un solo comando lo apunta a `taxilane`, junto con `WorktreeRemove` para que la limpieza también pase por Taxilane, y con los hooks que informan del estado del agente ([más abajo](#estados-de-los-agentes-fuera-de-herdr)):

```bash
taxilane hooks install
```

Muestra lo que va a añadir a tu `~/.claude/settings.json` y pregunta antes de escribir; `--yes` se salta la pregunta. El resto de tus ajustes y hooks se conserva, ejecutarlo otra vez no cambia nada y, tras actualizar Taxilane, solo añade o reemplaza los hooks que cambiaron. `taxilane hooks install --project` escribe en su lugar el `.claude/settings.json` del worktree donde lo ejecutas (compartido con el equipo), `taxilane hooks status` dice si están instalados, desactualizados o ausentes y `taxilane hooks uninstall` los quita. La app de escritorio hace lo mismo desde Ajustes › Claude Code, con "Instalar", "Actualizar" y "Quitar", y lo sugiere una vez cuando encuentra un agente Claude sin estado conocido. Se respeta `CLAUDE_CONFIG_DIR`. Un archivo de ajustes que no sea JSON válido nunca se sobrescribe. Si un archivo de ajustes o de instrucciones es un enlace simbólico, por ejemplo a tus dotfiles, Taxilane escribe en el archivo al que lleva y conserva el enlace. Consulta [Archivos enlazados](#archivos-de-ajustes-e-instrucciones-enlazados).

Los hooks que instala, todos de tipo `command`:

| Evento | Comando |
|---|---|
| `WorktreeCreate` | `taxilane hook worktree-create` |
| `WorktreeRemove` | `taxilane hook worktree-remove` |
| `SessionStart` | `taxilane hook session-start` |
| `UserPromptSubmit`, `Notification`, `Stop`, `SessionEnd` | `taxilane hook agent-state` |
| `PreToolUse`, para los comandos `Bash` que mencionan `computer` (`"if": "Bash(*computer *)"`) | `taxilane hook desktop-turn` |
| `PreToolUse`, para las herramientas de computer use de Claude que actúan sobre el escritorio (clics, escritura, teclas, desplazamiento, abrir una app, escribir el portapapeles, lotes) | `taxilane hook desktop-turn` |

El hook `SessionEnd` se instala con `"timeout": 10`. Claude Code da a los hooks de ese evento 1,5 segundos salvo que declaren más, y pasado ese tiempo los cancela, lo que en una máquina cargada podía dejar el registro de la sesión o su turno del escritorio sin liberar. Un hook sin ese límite, o con uno menor, cuenta como desactualizado; uno mayor puesto a mano se conserva.

Los hooks ejecutan `taxilane`, así que debe estar en el `PATH` del shell desde el que ejecutas Claude Code. En la app de escritorio, Preferencias y el aviso de hooks del tablero muestran este requisito junto a "Instalar", lo mantienen desactivado hasta que el comando esté disponible y ofrecen "Instalar herramienta de línea de comandos" (consulta [El comando `taxilane`](guide/installation.es.md#el-comando-taxilane)). Cuando los hooks están instalados pero el comando está incompleto o apunta a una app que ya no está, los hooks no pueden ejecutarse, y un aviso sobre el tablero ofrece "Reparar herramienta de línea de comandos".

Qué pasa entonces:

- `claude -w TASK-123` le pide el worktree a `taxilane`. Se crea en `feature/TASK-123` dentro de la carpeta de worktrees de tu proyecto de Taxilane, o en `.claude/worktrees/` (donde los pone normalmente Claude Code) si el repositorio no tiene proyecto, y se provisiona. Claude Code arranca la sesión dentro.
- Ejecutar otra vez `claude -w TASK-123` reutiliza ese worktree.
- Cuando Claude Code elimina el worktree (eliges eliminarlo al salir, o no tenía cambios), `taxilane` lo elimina y borra su rama solo si está mergeada; una rama con trabajo se conserva.
- Con este hook Claude Code deja de procesar `.worktreeinclude` por su cuenta; lo lee Taxilane, así que sus archivos se siguen copiando.
- `SessionStart` añade las variables `env` del worktree al `CLAUDE_ENV_FILE` de la sesión, así que todos los comandos Bash que ejecuta Claude las ven (`$PORT`), y le dice a Claude qué variables tiene este worktree, sin sus valores. Solo lo hace en un repositorio registrado como proyecto, y solo entrega las variables declaradas cuando el repositorio está aprobado; mientras están pendientes de aprobación, las nombra y le dice a Claude que te pida revisarlas con `taxilane trust` en vez de aprobarlas él. También le da a la sesión las [reglas de flujo de Taxilane](#reglas-de-flujo-de-taxilane): una lista corta adaptada a donde se ejecuta, que incluye cómo arrancar el emulador o el simulador de iOS cuando el repositorio usa esos providers. Sus reglas de flujo llegan a cualquier sesión que arranque dentro de un worktree o del checkout principal de un repositorio Git, también sin `--worktree` y también cuando el repositorio no declara `env` (entonces no hay línea de variables y no se escribe nada en `CLAUDE_ENV_FILE`).
  En un repositorio con el provider del emulador o del simulador de iOS o con un pool propio, las variables de dispositivo (`ANDROID_SERIAL`, `IOS_SIMULATOR_UDID`, las de los dispositivos físicos y las de los pools) se mantienen al día durante toda la sesión: antes de cada comando, una línea de `CLAUDE_ENV_FILE` lee los dispositivos que tiene el worktree en ese momento, así que un dispositivo conseguido después de arrancar la sesión, también tras un `--wait`, llega al siguiente comando, y uno liberado desaparece. Solo ejecuta `taxilane hook session-env` cuando han cambiado las reservas del worktree o los préstamos de dispositivos de la máquina.

Claude Code solo ejecuta los hooks de proyecto de un repositorio cuando has aceptado confiar en su carpeta. Si los hooks están en el `.claude/settings.json` del repositorio y nunca has ejecutado `claude` ahí, `claude -w` se detiene con "Workspace trust not yet accepted": ejecuta `claude` una vez en el repositorio, acepta el diálogo de confianza y vuelve a intentarlo. Los hooks de `~/.claude/settings.json` no lo necesitan en los repositorios en los que ya confías.

El worktree nuevo parte del HEAD del worktree donde se ejecuta Claude Code (el commit actual del checkout principal si empiezas ahí), como `taxilane new`, y el ajuste `worktree.baseRef` de Claude Code no se aplica. Comprobado con Claude Code 2.1.306.

### Estados de los agentes fuera de Herdr

Los hooks `agent-state` registran si cada sesión de Claude está trabajando (`UserPromptSubmit`), bloqueada (una `Notification` que te espera, por ejemplo un permiso), terminada (`Stop`, o una `Notification` que avisa de que el prompt lleva inactivo) o cerrada (`SessionEnd`). La app de escritorio y `taxilane status` muestran ese estado para los agentes Claude sin Herdr, y un agente bloqueado o terminado pone su worktree en "Esperándote".

- Cada sesión es un archivo pequeño en la carpeta Git propia del worktree (`<git-dir>/taxilane/agent-sessions/`), así que nunca aparece como un cambio, no se copia a otros worktrees y desaparece con el worktree.
- Un registro cuenta solo mientras su proceso de Claude sigue en marcha; los que deja un cierre abrupto se ignoran y se borran.
- Un turno que termina mientras sigue en marcha un subagente que lanzó en segundo plano está en segundo plano, no terminado, hasta que el subagente responde o Claude Code avisa de que la sesión está inactiva. Necesita Claude Code 2.1.145 o posterior.
- Las notificaciones que solo informan, como la de una sesión en segundo plano que ha terminado (`agent_completed`) o un inicio de sesión completado, dejan el estado como estaba. Una de un tipo que Taxilane no conoce se lee como bloqueada.
- Conceder un permiso no dispara ningún hook. Una sesión bloqueada cuyo transcript se escribe después se lee como trabajando, así que el estado sigue a la concesión del permiso.
- Una sesión terminada vuelve a leerse como trabajando cuando su conversación sigue sin un prompt, como al acabar un comando en segundo plano. Cualquier otra cosa que Claude Code escriba en el transcript, como el resumen para cuando estás ausente, la deja terminada.
- Cuando Herdr u [Orca](#orca) también informan del agente, se usa su estado, salvo en un turno que espera a un subagente: sigue en segundo plano a menos que digan que está bloqueado, o que Herdr lo dé por terminado o inactivo.
- Cuando ni los hooks, ni Herdr ni Orca dan estado a un agente Claude, Taxilane toma el que el propio Claude Code guarda para cada sesión viva en su registro (`~/.claude/sessions/`): ocupada como trabajando, esperando como bloqueado, e inactiva como terminado tras un turno o como inactivo antes del primero. También se muestra con `stateSource` `claude-code`.
- Los demás agentes (Codex, Gemini…) no tienen esos hooks y se muestran sin estado salvo que Herdr los informe.
- Cuando la sesión que tiene el [turno del escritorio](guide/cli.md#desktop) termina su respuesta (`Stop`) o acaba (`SessionEnd`), el turno se libera para el siguiente agente que espera.
- Estas sesiones registradas también protegen el emulador y el simulador de un worktree: una sesión trabajando renueva la concesión del dispositivo y nunca se le libera por debajo, mientras que una bloqueada se libera la última. Los estados de Herdr no se usan para esto. Ver [Providers](guide/providers.md).

## Herdr

[Herdr](https://herdr.dev) es un multiplexor de terminal para agentes de IA: mantiene sus sesiones en segundo plano y muestra cuál está trabajando, bloqueado o ha terminado. Herdr ejecuta los agentes y Taxilane crea y prepara los worktrees en los que trabajan.

**Flujo recomendado.** Crea el worktree desde Taxilane (la app de escritorio o `taxilane new`), para que quede en la carpeta de worktrees del proyecto, provisionado, con sus puertos y su entorno. Después usa la acción "Abrir en Herdr" de su fila en la app de escritorio: Herdr lo abre como worktree de su repositorio, agrupado bajo el espacio del repositorio como su propio "Open worktree…", enfocado, con un único panel cuya shell ya tiene el entorno del worktree (`PORT`, `ANDROID_SERIAL`, …, todo lo que imprime `taxilane env`), y ejecuta ahí el comando del agente del proyecto, el mismo que copia "Copiar comando". Si Herdr ya tiene ese worktree abierto con un agente en marcha, la acción solo enfoca el panel de ese agente y no escribe nada; si el espacio de trabajo está abierto pero su agente ya no está, arranca el agente en un panel nuevo de ese espacio de trabajo con el mismo entorno y no toca los demás paneles. Cada vez que escribe el comando del agente espera hasta 10 segundos a que Herdr lo detecte, y si no, informa de un error que nombra el panel y el comando. El servidor de Herdr tiene que estar en marcha (`herdr`); la acción llama directamente a `herdr` y no necesita `taxilane` en ningún `PATH`. Desde una terminal, o desde un agente, `taxilane open <id de tarea> --herdr` hace lo mismo (`--agent <nombre>` elige otro de los agentes del proyecto).

**Otra sesión en el mismo checkout.** Algunos trabajos necesitan varias sesiones en un checkout porque un worktree no les sirve, por ejemplo el checkout principal de un repositorio que lee una bóveda de Obsidian. `taxilane open <id de tarea | ruta> --herdr --new` arranca otra sesión de agente en vez de enfocar la viva: si el espacio de trabajo está abierto, añade una pestaña enfocada en la carpeta del checkout con su entorno y arranca ahí el agente, sin tocar las otras pestañas. La nueva sesión de Claude recibe `-2`, `-3`… tras su nombre, y la línea lo indica, para que la sesión que la abrió pueda enviarle mensajes. Sirve también para el checkout principal, pero no en una carpeta multirepo. La app de escritorio y `taxilane status` muestran cada sesión como un agente propio, con su propio estado, sea cual sea el runner en el que se ejecuta.

**Abrir sin quitarte el foco.** Un agente que abre worktrees por ti debe ejecutar `taxilane open <id de tarea> --herdr --no-focus`: el worktree se abre y su agente arranca en segundo plano mientras sigues escribiendo en tu panel. Las [reglas de flujo](#reglas-de-flujo-de-taxilane) ya se lo dicen a los agentes. Sin la opción, `open` te lleva al agente. También sirve con `--orca` y `--herdr-app`, siempre que la aplicación esté ya en marcha: `open` no la arranca, porque su ventana te quitaría el foco, y te lo dice.

**Estados de los agentes.** Mientras Herdr está en ejecución, la app de escritorio y `taxilane status` muestran el estado que Herdr informa de cada agente de un worktree: trabajando, bloqueado (esperándote, por ejemplo ante una petición de permiso), terminado o inactivo. Un worktree cuyo agente está bloqueado o terminado aparece en "Esperándote", y "Abrir en Herdr" enfoca el panel de ese agente en lugar de solo abrir el workspace. Los agentes que ve Herdr cuentan como en ejecución aunque la lista de procesos no los vea, así que la limpieza conserva sus worktrees. Si Herdr no está instalado o su servidor no está en marcha, los agentes se muestran sin estado y no se informa de ningún error; tras un fallo, Taxilane consulta a Herdr como mucho cada 30 segundos.

**El estado de Taxilane en la barra de Herdr.** El estado propio de Herdr no distingue un agente que ha terminado de uno cuyo turno acabó mientras sigue un proceso en segundo plano, y su terminado/inactivo depende de si miraste el panel. Por eso Taxilane muestra su propio estado en la barra de agentes de Herdr, y puedes cambiar de agente solo desde Herdr con la app de escritorio cerrada. Cada sesión de Claude Code en un panel de Herdr se muestra con el estado de Taxilane tras el nombre, por ejemplo `claude · te necesita`, `claude · terminado` o `claude · en segundo plano`, en el idioma de la app (Preferencias); mientras trabaja se ven el nombre y el estado propios de Herdr, también con el estado en ese idioma (`trabajando`, `inactivo`). Taxilane lo envía con la metadata de presentación de los paneles de Herdr (`herdr pane report-metadata`, Herdr 0.9.5 o posterior): el icono, el estado, las esperas y las notificaciones de Herdr no cambian, y el nombre vuelve a ser `claude` cuando el agente sale.

- Los hooks `agent-state` de Claude Code envían en segundo plano el estado que registran al panel en el que se ejecutan, tras cada prompt, parada y notificación, y lo borran cuando empieza y termina la sesión (una conversación que se compacta sigue, así que su estado se queda), así que cada sesión muestra su propio estado aunque varias compartan worktree, y un agente que ha terminado se ve terminado hayas mirado o no su panel. Los hooks tienen que estar instalados (`taxilane hooks install`); la app de escritorio no hace falta.
- Tras `te necesita` o `en segundo plano`, ese envío en segundo plano revisa el panel cada 5 segundos, durante 12 horas como mucho: vuelve al estado propio de Herdr en cuanto respondes o descartas el aviso, y muestra `terminado` en cuanto acaban los procesos en segundo plano. Un permiso resuelto tan rápido que Herdr no llegó a mostrarlo bloqueado deja de verse como `te necesita` tras unos 10 segundos de trabajo. Un turno que acaba con un subagente trabajando en segundo plano también se ve `en segundo plano`, aunque Herdr cuente esa espera como trabajo. Mover el panel a otra pestaña o espacio de trabajo no lo pierde. Cuando un envío más nuevo de la misma sesión empieza a revisar, el anterior se detiene: el más nuevo se anota en `~/.taxilane/herdr-watches/`, en un archivo por sesión que se borra cuando la revisión termina. Donde no se pueden listar los procesos en segundo plano, como en Windows, un turno acabado se ve `terminado`.
- Un `claude` lanzado por el propio agente del panel (por ejemplo `claude -p` desde una herramienta) no envía nada a ese panel.
- Los demás agentes conservan el nombre y el estado propios de Herdr, que es lo que Taxilane sabe de ellos.
- Si Herdr no está instalado o en marcha, rechaza el envío o no responde en 5 segundos, no se muestra nada y nada falla.

La misma etiqueta está en el token `state_text` de Herdr, y Taxilane lo colorea por estado: la primera vez que envía algo a un panel, añade esta disposición al `config.toml` que lee Herdr (`HERDR_CONFIG_PATH`, o el de `$XDG_CONFIG_HOME/herdr/`, `%APPDATA%\herdr\` en Windows o `~/.config/herdr/`) y lo recarga, así que basta con actualizar Taxilane. Lo hace una sola vez y nunca si tu configuración ya organiza la barra; si Herdr rechaza la disposición, Taxilane restaura el archivo. Una configuración que Herdr ya rechaza por otro motivo se queda como está, y recibe los colores en el primer envío después de que la arregles. Una configuración que no se puede escribir, como la que gestiona Nix, también se queda como está: Taxilane lo anota una sola vez en `~/.taxilane/logs/diagnostics.log` y añade los colores si pasa a ser escribible. Un `config.toml` enlazado sigue siendo un enlace y, si Herdr no responde a la recarga, Taxilane lo vuelve a intentar en el siguiente envío. Borra el bloque para volver a la disposición de Herdr, y Taxilane no lo volverá a añadir. Si los colores nunca aparecieron, borra `~/.taxilane/herdr-sidebar-colors` y Taxilane los añadirá en el siguiente envío. Para añadirlo a mano junto a tu propia disposición, cópialo (cada tabla en línea en una sola línea) y ejecuta `herdr server reload-config`:

```toml
[ui.sidebar.agents]
rows = [
  ["state_icon", "machine", "workspace", "tab"],
  ["agent"],
  [{ token = "state_text", rules = [{ equals = "needs you", fg = "#f5a524", bold = true }, { equals = "te necesita", fg = "#f5a524", bold = true }, { equals = "done", fg = "#4ade80" }, { equals = "terminado", fg = "#4ade80" }, { equals = "in background", fg = "#60a5fa" }, { equals = "en segundo plano", fg = "#60a5fa" }, { equals = "working", dim = true }, { equals = "trabajando", dim = true }] }],
]
```

No uses el "New worktree" de Herdr (ni `herdr worktree create`) en proyectos de Taxilane: Herdr coloca siempre esos checkouts en su propia carpeta (`~/.herdr/worktrees/<repo>/<rama>`, o el `[worktrees] directory` de su `config.toml`), fuera de la carpeta de worktrees del proyecto, y Taxilane los muestra con el origen Herdr.

**Camino de rescate: el plugin de Taxilane para Herdr.** Para los worktrees que se creen desde Herdr de todos modos, por error o porque un agente usa la API de Herdr, instala una vez el plugin:

```bash
herdr plugin install CiroFeliu/Taxilane/integrations/herdr
```

El plugin se instala desde la rama por defecto del repositorio, `develop`, así que puede ir por delante del `taxilane` publicado; la versión de su manifiesto se sube a la de cada release de Taxilane justo antes de esa release. El manifiesto y las notas del plugin están en [`integrations/herdr/`](https://github.com/CiroFeliu/Taxilane/tree/main/integrations/herdr) en el repositorio. En cada worktree que crea Herdr ejecuta `taxilane hook herdr`, que lo provisiona igual que `taxilane provision`: ficheros de `.taxilane.json` y `.worktreeinclude`, los ficheros locales de tu proyecto, puertos reservados y `envFile`, un nombre de proyecto de Docker Compose propio con sus propios puertos, y `GRADLE_OPTS`/`MAVEN_OPTS` que limitan la memoria y el tiempo inactivo de los daemons de build. Cuando el repositorio tiene un proyecto de Taxilane y el worktree queda fuera de su carpeta de worktrees, además muestra una notificación de Herdr que lo avisa y recomienda crear los worktrees desde Taxilane.

El plugin también escucha `worktree.removed`: cuando quitas un worktree desde Herdr ("Remove worktree" o `herdr worktree remove`) en un repositorio con un proyecto de Taxilane, `taxilane hook herdr` borra su rama si Git la considera mergeada, y la conserva si no, igual que al eliminarlo desde Taxilane. Ejecuta `herdr plugin update` para tenerlo en una instalación existente.

En el otro sentido no hace falta el plugin: eliminar un worktree desde Taxilane (la acción de eliminar de la fila, "Limpiar", `taxilane clean --yes` o la eliminación de Claude Code) también cierra su workspace de Herdr, y el agente que se ejecuta en él, una vez eliminado el worktree. Los diálogos avisan antes de qué worktrees están abiertos en Herdr; si Herdr no está instalado o en marcha no cambia nada, y si falla el cierre del workspace la eliminación sigue contando y un aviso muestra el mensaje de Herdr.

- El plugin ejecuta `taxilane`, así que tiene que estar en el `PATH` de la shell desde la que arrancas Herdr (el servidor en segundo plano de Herdr conserva el entorno de esa shell; reinícialo con `herdr server stop` después de instalar `taxilane`). `herdr plugin log` muestra cada ejecución con los ficheros copiados, o el error.
- Herdr abre el workspace nuevo un instante antes de que se ejecute el plugin; un agente que arranques al momento podría encontrarse los ficheros todavía copiándose.
- El plugin no escribe nada en la shell del workspace nuevo. Sus variables llegan a los agentes por los caminos de siempre: el hook `SessionStart` de Claude Code de arriba, el `envFile` o `direnv` (ver más abajo).

## Orca

[Orca](https://onorca.dev) es una app de escritorio para ejecutar agentes de programación en worktrees: lista los worktrees de cada repositorio, abre terminales en ellos y muestra qué agente está trabajando, esperando o ha terminado. Orca es opcional: sin él no cambia nada. Taxilane funciona con Orca 1.4.243 o posterior, que busca como `orca` (`~/.local/bin`, `/opt/homebrew/bin`, `/usr/local/bin`, el bundle de la app en macOS y luego el `PATH`) o, en Linux, solo como `orca-ide`, porque allí `orca` suele ser el lector de pantalla de GNOME.

**Flujo recomendado.** Crea el worktree desde Taxilane y usa "Abrir en Orca" en su detalle o en el menú contextual de su fila, o `taxilane open <task id> --orca` desde una terminal o un agente (`--agent <nombre>` elige otro de los agentes del proyecto). Taxilane:

- arranca Orca si no está abierto y espera hasta 30 segundos;
- registra el repositorio en Orca si Orca no lo conoce y, cuando Orca ocultaría los worktrees que no ha creado en ese repositorio, cambia la visibilidad de "worktrees ajenos a Orca" de ese repositorio para mostrarlos (no cambia la de ningún otro);
- enfoca la terminal del worktree cuando Orca ya informa de un agente vivo en él (un turno terminado cuenta), sin escribir nada;
- si no, abre una terminal nueva y enfocada en el worktree que ejecuta el comando del agente del proyecto con el entorno del worktree (`env 'PORT=…' … claude -n <nombre de sesión>`, o `$env:NAME = '…'; …` en Windows) y espera hasta 10 segundos a que Orca informe del agente; si no, falla con la terminal y el comando. La terminal queda abierta en ambos casos.

Taxilane ejecuta el comando propio del proyecto en lugar del lanzador de agentes de Orca, que por defecto ejecuta Claude con acceso total, y las sesiones de Claude reciben el mismo nombre `-n` que en Herdr, así que los mensajes entre agentes les llegan.

**Otra sesión en el mismo checkout.** `taxilane open <id de tarea | ruta> --orca --new` arranca el agente en una terminal nueva enfocada aunque una de las terminales del checkout tenga un agente vivo, con el mismo entorno y un nombre de sesión terminado en `-2`, `-3`…, para un checkout al que no le sirve un worktree, como el checkout principal.

**Estados de los agentes.** Mientras Orca está abierto, la app de escritorio y `taxilane status` muestran el estado que Orca informa de cada agente: trabajando, bloqueado ("waiting" en Orca, por ejemplo ante un permiso) o terminado, con `stateSource` `orca`. El estado de Orca prevalece sobre el que registran los hooks de Claude Code. Taxilane pregunta a Orca una vez por refresco con `orca worktree ps`, nunca lo arranca para esto y, tras un fallo o con Orca cerrado, espera 30 segundos antes de volver a preguntar. Orca informa de estos estados mediante sus propios hooks de agente en `~/.claude/settings.json`, y también reconoce sin ellos un agente arrancado en un terminal nuevo. Con los hooks desactivados (`orca agent hooks off`, que se aplica al reiniciar Orca), Orca pierde la pista de un Claude cuyo terminal sobrevivió a un reinicio de Orca. Taxilane recurre entonces al registro de sesiones de Claude Code: "Abrir en Orca" encuentra ese Claude por el terminal que Orca dio a su proceso (`ORCA_TERMINAL_HANDLE`) y lo enfoca en lugar de arrancar un segundo agente, un agente que arranca Taxilane cuenta como arrancado en cuanto su sesión aparece en el registro, y el estado del agente sale del registro (ver [Estados de los agentes fuera de Herdr](#estados-de-los-agentes-fuera-de-herdr)). Encontrar el terminal lee el entorno del proceso, algo que Taxilane puede hacer en macOS y Linux pero no en Windows.

**Tablero, comentario y enlaces.** Mientras Orca está abierto, Taxilane mantiene cada worktree que lista Orca al día con su propia vista, en el refresco de la app de escritorio, después de "Abrir en Orca" o `taxilane open --orca`, después de `taxilane hook orca setup`, después de cada hook `agent-state` de Claude Code (en segundo plano, así que no hace falta tener abierta la app de escritorio) y con [`taxilane orca sync`](guide/cli.es.md#orca):

- **Estado del tablero.** Los worktrees nuevos van a `todo`, los que tienen un agente trabajando, esperándote o con trabajo sin terminar a `in-progress`, los publicados (o inactivos) a `in-review` y los fusionados a `completed`. Taxilane solo escribe el estado cuando cambia el estado del worktree, así que una tarjeta que muevas a mano se queda donde la pusiste hasta entonces.
- **Comentario.** El comentario muestra el resumen de Taxilane, como `Taxilane: unfinished · 3 uncommitted changes · 2 commits not pushed`. Solo se escribe mientras el comentario está vacío o sigue siendo de Taxilane; un comentario que escribas en Orca se conserva.
- **Enlaces.** Con la línea de comandos de GitHub (`gh`) instalada y con sesión iniciada, se enlaza la pull request de una rama publicada, y también la issue cuyo número da nombre a la rama (`123-login`, `issue-123` o `gh-123`) cuando existe. Un enlace que ya tenga Orca nunca se sustituye ni se borra. Taxilane pregunta a GitHub como mucho una vez cada 10 minutos por worktree, contando la app, los hooks y la línea de comandos.

El worktree principal, los worktrees que Orca no lista y los espacios de trabajo de carpeta no se tocan, y Orca nunca se arranca para esto. Una actualización fallida nunca hace fallar la acción: la línea de comandos imprime `taxilane: couldn't update <path> in Orca: …` y la app lo vuelve a intentar en el siguiente refresco.

**Qué hace el agente.** Junto con los estados, Orca informa de a qué espera cada agente, qué se le pidió y qué dijo por última vez. El detalle del worktree muestra, bajo cada agente que informa Orca, la herramienta a la que espera con su entrada (solo mientras está bloqueado, por ejemplo `Esperando a Bash: npm test` ante un permiso), su prompt y su último mensaje, cada uno recortado a tres líneas, y `taxilane status --json` los da en el `activity` de cada agente.

**Puertos que ve Orca.** Orca asocia los puertos que escuchan en el equipo al worktree en el que se ejecuta su proceso, también en los worktrees que solo muestra, como los de Taxilane. Junto con los estados, Taxilane los lee con un único `orca ports --all` por refresco, con las mismas reglas: el detalle del worktree los lista tras los puertos que reserva Taxilane, con el proceso y la dirección que un servidor de desarrollo imprimió en una terminal de Orca, y marca los puertos reservados que Orca ve escuchando; `taxilane status` añade `listening=<puertos>` y su JSON `listeningPorts`.

**Origen.** Los worktrees que creó Orca se etiquetan como "Orca". Un worktree de Taxilane abierto en Orca conserva su etiqueta de Taxilane. Mientras no se puede preguntar a Orca, los worktrees dentro de la carpeta donde Orca creó uno por última vez, o de `~/orca/workspaces`, se etiquetan como "Orca".

**Worktrees creados desde Orca.** Orca crea sus worktrees en su propia carpeta con ramas llamadas `<usuario de git>/<nombre>`. Mejor créalos desde Taxilane. Para los que se creen desde Orca de todos modos, añade Taxilane al `orca.yaml` del repositorio, como se describe en [Configuración](guide/configuration.md#orca): `taxilane hook orca setup` los aprovisiona como `taxilane provision` y avisa cuando quedan fuera de la carpeta de worktrees del proyecto, y `taxilane hook orca archive` libera su emulador, su simulador y sus daemons de Gradle inactivos antes de que Orca los elimine.

**Eliminación.** Eliminar un worktree desde Taxilane (la acción de eliminar, "Limpiar", `taxilane remove`, `taxilane clean --yes` o la eliminación de Claude Code) también cierra sus terminales de Orca, y los agentes que tienen, una vez eliminado; si esas shells bloquean la carpeta, se cierran sus terminales y se reintenta la eliminación una vez. Los diálogos y la simulación de `taxilane clean` avisan antes de qué worktrees tienen terminales de Orca. Si Orca no está instalado o abierto, no cambia nada y Orca no se arranca; si el cierre falla, la eliminación cuenta igualmente y un aviso muestra el mensaje de Orca.

**Computer use.** El computer use de Orca es su comando `orca computer`, que el agente ejecuta desde su shell para hacer clic, escribir y pulsar teclas en la ventana de otra app. Con los [hooks](#claude-code) de Taxilane instalados, Claude Code toma el [turno del escritorio](guide/cli.md#desktop) de la máquina para el worktree antes de cada comando `orca computer` que actúa sobre el escritorio, renovándolo mientras el agente sigue actuando, y el turno se libera al terminar la respuesta, como con cualquier otro computer use. Mientras otro worktree tiene el turno, o hay otros esperándolo, el comando se bloquea y se le dice al agente quién tiene el escritorio y hasta cuándo, y que lo espere con `taxilane desktop acquire --wait` en segundo plano. Los comandos que solo miran (`capabilities`, `permissions`, `list-apps`, `list-windows` y `get-app-state` sin `--restore-window`) nunca necesitan el turno. Los demás agentes en Orca, como Codex, no ejecutan los hooks de Taxilane y solo reciben la regla de la [guía de flujo](#reglas-de-flujo-de-taxilane).

**Emuladores.** En un repositorio con el [proveedor de emuladores](guide/providers.md#emulador-de-android), arrancar el emulador de un worktree (`taxilane emulator start`, o Arrancar en la app) mientras ese worktree está abierto en un Orca en marcha muestra además el emulador en la vista de emuladores del worktree en Orca, con imagen en vivo, aunque se ejecute sin ventana. Abrir un worktree en Orca mientras su emulador está en marcha también lo muestra ahí, y la terminal del agente queda delante. Taxilane nunca arranca Orca ni el emulador para esto, y si Orca no puede mostrarlo, el arranque o la apertura siguen saliendo bien (`taxilane emulator start` dice por qué en la salida de errores). Orca solo añade la vista de emuladores a un worktree que ya tiene alguna pestaña: tras arrancar el emulador en un worktree sin terminales en Orca, abre una allí y arráncalo otra vez, o abre el worktree con Taxilane. Parar el emulador no necesita nada de Orca: su vista conserva el último fotograma hasta que el siguiente arranque la vuelve a mostrar en vivo. Cierra la pestaña de emulador de Orca en vez de usarla para parar el emulador. Una pestaña abierta desde el menú "+" de Orca, donde eliges el dispositivo a mano, apaga el emulador al cerrarla. Taxilane lo muestra entonces como parado, y `taxilane emulator start` lo arranca de nuevo.

**Simuladores de iOS.** En un repositorio con el [proveedor de simuladores de iOS](guide/providers.md#simulador-de-ios), el simulador del worktree se muestra igual en su vista de emuladores de Orca: cuando `taxilane simulator start` (o Arrancar en la app) lo arranca mientras el worktree está abierto en un Orca en marcha, y cuando el worktree se abre en Orca con su simulador arrancado. Apagar el simulador tampoco necesita nada de Orca. La vista de Orca muestra un dispositivo por worktree. Cuando el simulador de un worktree está arrancado y además tiene un emulador en marcha o retiene un dispositivo físico Android, Taxilane muestra uno de ellos con Orca 1.4.305 o posterior: el que se acaba de arrancar u obtener y, al abrir el worktree, el dispositivo físico o, si no, el emulador. El otro sigue en marcha, y arrancarlo de nuevo lo muestra. Las versiones de Orca anteriores a la 1.4.305 apagan el simulador que mostraban cuando se muestra otro dispositivo en ese worktree, así que con ellas, o cuando no se puede leer la versión de Orca, Taxilane no muestra ninguno y dice por qué (`orcaView: skipped` en un arranque o al obtener un dispositivo, y un aviso de la línea de comandos y del mensaje de la app al abrir). En esas versiones, elegir a mano otro dispositivo en la vista de un worktree que muestra su simulador también apaga ese simulador. En cualquier versión, Orca apaga un simulador que arrancó ella misma, por ejemplo desde su selector de dispositivos, cuando otro dispositivo ocupa su lugar. `taxilane simulator start` lo arranca de nuevo.

**Multirepos.** En la carpeta de un multirepo, `taxilane open <id> --orca` y "Abrir todo en Orca" de la cabecera del grupo abren cada worktree del grupo bajo su propio repositorio de Orca, y `taxilane open --orca` y "Abrir agente del multirepo en Orca" ejecutan el agente del multirepo en el espacio de trabajo de Orca de la carpeta del multirepo. Una carpeta que no es un repositorio Git necesita antes una preparación única en la app de Orca; ver [Multirepos y grupos](guide/multirepo.md#grupos). Mientras Orca informa de un agente en ese espacio de trabajo, la vista del multirepo muestra su estado como el del agente de un worktree.

## App de Herdr

La [app de escritorio de Herdr](https://herdr.dev) es la app de ventana de Herdr: espacios con pestañas de terminales, ejecutados por su propio servidor, herdr-core. No comparte nada con Herdr en la terminal (su propio servidor, ajustes en `~/.config/herdr-app` y carpeta de worktrees), así que Taxilane la trata como un tercer runner. Es opcional: sin ella no cambia nada. Taxilane encuentra sus dos comandos, `herdr-app` (la ventana) y `hc` (herdr-core), en el `PATH` o en `~/.local/bin`.

**Flujo recomendado.** Crea el worktree desde Taxilane y usa "Abrir en la app de Herdr" en su detalle, el menú contextual de su fila, la paleta de comandos, la bandeja o la barra de menús, o `taxilane open <task id> --herdr-app` desde una terminal o un agente (`--agent <nombre>` elige otro de los agentes del proyecto). Taxilane:

- arranca la app cuando su ventana no está abierta y espera hasta 30 segundos a que acepte comandos, y falla sin cambiar nada si no lo hace;
- enfoca el agente cuando un terminal que la app muestra en la carpeta del worktree informa de un estado de agente, sin escribir nada; con varios agentes allí, la app de escritorio enfoca el terminal del que te necesita primero;
- si no, abre una pestaña nueva en el espacio abierto del worktree, o un espacio nuevo enfocado con el nombre del worktree si no tiene ninguno, que ejecuta el comando del agente del proyecto con el entorno del worktree, y espera hasta 10 segundos a que herdr-core informe del agente, o a que el registro de sesiones de Claude Code muestre su sesión, y falla nombrando el terminal y el comando si no pasa ninguna de las dos cosas. El terminal queda abierto en cualquier caso.

Las sesiones de Claude reciben el mismo nombre `-n` que en Herdr y Orca, así que los mensajes entre agentes les llegan. `taxilane open --herdr-app --json` informa de `herdr_app` (`opened`, `started-agent` o `focused`), el `terminal` del agente, `agent` y `session_name`.

**El entorno del worktree.** Los comandos de la app reciben un programa que ejecutar pero no un entorno, así que el agente se ejecuta detrás de un prefijo `env`: `/bin/sh -c "PORT='…' … claude -n <nombre de sesión>"`, o `powershell.exe -NoExit -Command "$env:PORT = '…'; …"` en Windows. Solo el agente recibe las variables: el shell que la app deja abierto cuando el agente termina no las tiene, como en Orca. Ejecuta `eval "$(taxilane env)"` en él, o usa el `envFile` o `direnv`, cuando las necesites en ese shell.

**Otra sesión en el mismo checkout.** `taxilane open <task id | ruta> --herdr-app --new` arranca el agente en una pestaña nueva del espacio del checkout aunque uno de sus terminales ejecute un agente vivo, con un nombre de sesión acabado en `-2`, `-3`…, para un checkout al que no le encaja un worktree, como el checkout principal.

**Estados de los agentes.** Mientras herdr-core está en marcha, la app de escritorio y `taxilane status` muestran el estado que la app informa de cada agente de un worktree: trabajando, bloqueado (también cuando el agente informa de un error), terminado o inactivo, con `stateSource` `herdr-app`. Un worktree cuyo agente está bloqueado o ha terminado aparece en "Esperándote", y al hacer clic en el agente se enfoca su propio terminal en la app, aunque otros agentes corran en otros terminales del worktree. Taxilane lee herdr-core una vez por refresco para todos los proyectos con `hc ls --json`, asigna los terminales a los worktrees por carpeta y nunca arranca herdr-core ni la ventana para esto: primero comprueba que el socket de herdr-core acepta conexiones. Tras una lectura fallida espera 30 segundos antes de volver a preguntar. Un agente que hace `cd` fuera de su worktree deja de asignarse a él. Un terminal en una subcarpeta pertenece a su worktree, o al checkout principal, y al abrirlo también se enfoca ese terminal; uno en un checkout anidado dentro (una carpeta con su propio `.git`) no.

**Eliminación.** Eliminar un worktree desde Taxilane (la acción de eliminar, "Limpiar", `taxilane remove`, `taxilane clean --yes` o la eliminación de Claude Code) también cierra su espacio de la app de Herdr y los agentes que hay en él una vez eliminado el worktree: con la ventana abierta se cierra el espacio (`herdr-app do space.close`); sin ella, herdr-core termina los terminales del worktree (`hc kill`). Una carpeta bloqueada por esos shells hace que se cierren y la eliminación se reintenta una vez. Los diálogos y la simulación de `taxilane clean` dicen antes qué worktrees tienen terminales de la app de Herdr. Si herdr-core no está en marcha, no cambia nada ni se arranca nada; si cerrar falla, la eliminación cuenta igualmente y un aviso muestra el mensaje de la app.

**Worktrees creados en la app.** «New worktree» de la propia app deja los checkouts en su carpeta de worktrees, `<carpeta>/<repositorio>/<rama>`, donde `carpeta` es `worktrees.directory` del `settings.json` de la app (`~/.herdr/worktrees` si no lo define, la misma por defecto que Herdr en la terminal). Mientras la app de escritorio de Taxilane está abierta, revisa esa carpeta con el intervalo de refresco de la ventana oculta (15 segundos por defecto), sin instalar nada en la app:

- un checkout nuevo de un repositorio con proyecto de Taxilane se provisiona como lo hace `taxilane provision`, en la revisión siguiente a la que lo ve por primera vez, salvo que Taxilane ya lo provisionara (el plugin de Herdr, `taxilane new` o `taxilane provision`); un repositorio que no has aprobado recibe sus archivos pero no sus comandos posteriores a la creación;
- cuando un checkout que vio ha desaparecido y no lo quitó Taxilane, su rama se borra si está fusionada en la rama principal del proyecto, y se conserva si no, solo mientras esté marcado **Borrar las ramas fusionadas de los worktrees eliminados en la app de Herdr** en las preferencias de la app de escritorio, en **Herramientas** (aparece cuando la app de Herdr está instalada, desactivado por defecto, guardado como `herdrAppDeletesMergedBranches` en `~/.taxilane/settings.json`); mientras está desmarcado, Taxilane solo deja de seguir el checkout. Una rama que conservas al quitar un worktree desde Taxilane nunca se borra, por mucho tiempo que la app de escritorio siga cerrada, y una carpeta de repositorio que Taxilane no puede leer no hace que sus checkouts cuenten como quitados;
- lo que ha visto se guarda en `~/.taxilane/herdr-app-worktrees.json`, así que los checkouts creados o quitados con Taxilane cerrado se tratan en su siguiente arranque. El primer arranque solo anota lo que ya hay.

Los fallos y las ramas conservadas van al registro de diagnóstico; la sección «Archivos provisionados» del worktree muestra lo que falte, como en cualquier worktree. Las filas y `taxilane status` muestran el origen de estos worktrees como «App de Herdr» (`origin=herdr-app`). Cuando la app y Herdr en la terminal comparten la carpeta, el origen es la app de Herdr si es el runner en uso, y Herdr si no. Los checkouts de las máquinas remotas de la app no se cubren.

**Multirepos.** En una carpeta multirepo, `taxilane open <id> --herdr-app` y "Abrir todo en la app de Herdr" de la cabecera del grupo abren cada worktree del grupo como arriba, informando de cada uno, y `taxilane open --herdr-app` y "Abrir agente del multirepo en la app de Herdr" ejecutan el agente del multirepo en un espacio para la carpeta multirepo.


## Elegir el runner

Herdr, Orca y la app de Herdr son runners de primera clase. Elige el que usas en las preferencias de la app de escritorio, en **Herramientas** → **Runner por defecto**, que lista los instalados; se guarda en `~/.taxilane/settings.json`, así que `taxilane` también lo usa. El runner en uso es el que elegiste mientras esté instalado; si no, el primero instalado de Herdr, Orca y la app de Herdr, y Herdr si no hay ninguno. Decide:

- dónde abren la acción principal de apertura de un worktree, el elemento de apertura del menú Worktree y su atajo (Cmd+O en macOS, Ctrl+O en los demás), y qué ofrece el recorrido guiado;
- qué runner va primero en el detalle de un worktree, el menú contextual de su fila, la cabecera de un grupo y el menú del agente del multirepo (los demás siguen disponibles, en el orden Herdr, Orca, app de Herdr);
- dónde empieza el selector de "Nuevo cambio";
- dónde abre `taxilane open <destino>` cuando no pasas ninguno de `--herdr`, `--orca` y `--herdr-app`;
- qué runner nombran las reglas de flujo de abajo: `taxilane open <id> --orca` con Orca en uso, `--herdr-app` con la app de Herdr.

Las versiones de Taxilane anteriores al runner de la app de Herdr no pueden leer un fichero de ajustes que guarda la app de Herdr como runner, y vuelven a todos los ajustes por defecto. Antes de volver a una de ellas, elige Herdr u Orca como runner por defecto.

## Reglas de flujo de Taxilane

Los agentes que trabajan en los worktrees de Taxilane suelen romper su flujo: cambian la rama del worktree en el que arranca la sesión, crean worktrees fuera de `taxilane`, escriben en el terminal de otra sesión o limpian worktrees sin preguntar. Las reglas que se derivan de cómo funciona `taxilane` están en un único catálogo, versionado con el binario, en cuatro temas: `worktrees`, `parallel`, `resources` y `cleanup`. Son valores por defecto: cada salida dice que el `AGENTS.md` del proyecto y tus propias instrucciones tienen prioridad. Las preferencias personales o de equipo (estilo de código, commits, formato o revisores de las pull requests) no forman parte de él; la única regla sobre pull requests apunta a un dato que registra Taxilane: abrirlas contra la rama que imprime [`taxilane base`](guide/cli.md#base).

- **Claude Code** recibe el subconjunto corto, adaptado a la sesión, desde el [hook `SessionStart`](#claude-code) (como máximo doce líneas, que terminan con un puntero al resto): la regla del checkout principal o del worktree, abrir sesiones con `taxilane open --herdr --no-focus` (u `--orca`, o `--herdr-app`), según el [runner en uso](#elegir-el-runner), y escribirles mensajes solo cuando ese runner está disponible (Herdr responde, u Orca o la app de Herdr están instalados), una línea para los dispositivos (emulador, simulador de iOS, CLI `android` de Google, agent-device y Flutter) y otra para las dependencias (node, python y `flutter pub get`), cada una solo con las partes que necesitan los providers del repositorio y un puntero a `taxilane guide resources` para las reglas completas, una línea que remite a `taxilane headless start` cuando declara la app de escritorio, una línea que dice que los builds y tests pesados se lanzan con `taxilane build run -- <command>`, y preguntar antes de `taxilane clean --yes`. Las reglas sobre acciones poco frecuentes se quedan fuera y se cuentan cuando ocurren: `taxilane new` imprime el commit del que parte una rama nueva, y el computer use de Claude (sus propias herramientas u `orca computer`) toma el [turno del escritorio](guide/cli.md#desktop) a través del hook `PreToolUse`, que solo lo detiene, explicando cómo esperar, cuando otro worktree tiene el turno. Si aun así se lanza un build pesado (Gradle, Maven, `xcodebuild`, `swift build` o `swift test`) fuera del [turno de build](guide/cli.md#build), el hook `PreToolUse` lo rechaza con el comando `taxilane build run --` que hay que lanzar en su lugar. Una sesión de backend no recibe ninguna regla sobre el escritorio, los emuladores o los simuladores.
- **Cualquier agente** puede leerlo todo con `taxilane guide [<tema>]`: primero las reglas que aplican donde se ejecuta y después las que no, cada una marcada con lo que necesita. `taxilane guide --plain` imprime todas las reglas sin mirar el directorio, así que también funciona fuera de un repositorio.
- **Los agentes sin hooks** (Codex, Gemini CLI, Cursor) reciben un bloque mínimo en el fichero tipo `AGENTS.md` que leen, que solo dice que ejecuten `taxilane guide`, de modo que las reglas salen siempre del binario instalado:

    ```bash
    taxilane guide install --agent codex      # ~/.codex/AGENTS.md (o $CODEX_HOME/AGENTS.md)
    taxilane guide install --agent gemini     # ~/.gemini/GEMINI.md
    taxilane guide install --project          # el AGENTS.md del worktree actual, que lee Cursor
    taxilane guide install --file <ruta>      # cualquier otro fichero
    taxilane guide status                     # installed, outdated o missing en cada uno
    taxilane guide uninstall --agent codex
    ```

    El bloque va entre `<!-- taxilane:guide v1 -->` y `<!-- /taxilane:guide -->`; todo lo demás del fichero se conserva byte a byte, instalar otra vez nunca lo duplica y un bloque antiguo se reemplaza. Muestra lo que va a escribir y pregunta `[y/N]` salvo con `--yes`. Cursor guarda las reglas de usuario en sus ajustes, no en un fichero, así que para él usa `--project` o `--file`. Claude Code no es un `--agent`: tiene el hook, y un bloque en el `AGENTS.md` del proyecto (que Claude Code lee a través de `CLAUDE.md`) le daría las reglas dos veces, algo de lo que avisa `taxilane guide status`.

### Migrar tus propias instrucciones

Si tu `AGENTS.md` ya repite estas reglas, ejecuta `taxilane guide --migrate --file <ruta>` y pásale la salida a tu agente. Imprime cada regla con su id y le pide al agente que liste lo que el fichero repite, proponga quitarlo y muestre el diff sin aplicar nada hasta que lo confirmes. El comando no lee ni escribe el fichero. `taxilane guide install` y `status` también avisan cuando el fichero menciona `taxilane new`, `taxilane open` o `taxilane clean` fuera del bloque, y nunca cambian ese texto. Para el `AGENTS.md` de un repositorio, haz lo mismo mediante una pull request.

### Archivos de ajustes e instrucciones enlazados

`taxilane hooks`, `taxilane guide`, `taxilane migrate`, `taxilane uninstall` y la app de escritorio escriben un archivo enlazado donde acaban sus enlaces, y los conservan. El texto previo a la confirmación nombra los dos extremos.

- **Tus propios archivos** (`~/.claude/settings.json`, `~/.codex/AGENTS.md`, `~/.gemini/GEMINI.md`) pueden llevar a cualquier sitio, como un repositorio de dotfiles.
- **Los archivos de un repositorio** (`--project`, o `--file` dentro de un repositorio) solo pueden llevar a un archivo del mismo worktree, fuera de su `.git`. Un repositorio puede venir de otra persona, y un enlace suyo podría llevar la escritura a cualquiera de tus archivos. También se rechaza el archivo de un worktree enlazado al checkout principal: ejecuta el comando en el checkout principal.

Taxilane no cambia nada y explica el motivo cuando el enlace se rechaza o está roto, y cuando el archivo no se puede escribir (como uno gestionado por Nix) o leer como texto UTF-8.

## Cursor

Los agentes en paralelo de Cursor ejecutan los comandos de configuración de `.cursor/worktrees.json` dentro de cada worktree nuevo. Provisiónalo ahí:

```json
{
  "setup-worktree": ["taxilane provision"]
}
```

Añade después tus otros comandos de preparación (`npm ci`, …). Cursor crea y nombra el worktree por su cuenta; Taxilane lo muestra como creado en otra ubicación. Los comandos de preparación no dejan variables en la shell del agente, así que para el entorno por worktree declara un `envFile` (el provisionado lo escribe) o empieza los comandos con `eval "$(taxilane env)" && …`.

## Codex

Los entornos locales de Codex ejecutan un script de preparación cuando crean un worktree para un hilo nuevo. Usa `taxilane provision` como ese script (o al principio de él). La documentación de Codex no dice en qué directorio se ejecuta el script; si no es el worktree nuevo, pásale su ruta: `taxilane provision <ruta del worktree>`. Esta receta aún no se ha verificado con Codex. Como con Cursor, usa un `envFile` o `eval "$(taxilane env)"` para el entorno por worktree.

## Cualquier otro agente o herramienta

- **Que Taxilane cree el worktree y luego arrancar el agente dentro:**

    ```bash
    cd "$(taxilane new TASK-123)" && codex
    ```

- **La herramienta crea el worktree y puede ejecutar un comando después:** ejecuta `taxilane provision <ruta del worktree>` (o `taxilane provision` a secas desde dentro).
- **Entorno por worktree en tu propia shell:** con [direnv](https://direnv.net), versiona un `.envrc` que contenga `eval "$(taxilane env)"`; cada worktree carga sus propios valores al entrar con `cd`. Sin direnv, ejecuta tú `eval "$(taxilane env)"`.
- **Limpiar lo que se haya acumulado, venga de donde venga:** `taxilane clean` lista los worktrees mergeados y los que ya no tienen carpeta; `taxilane clean --yes` los elimina.
