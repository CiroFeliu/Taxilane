# Proceso de release

Cómo se corta y publica una nueva versión del instalador de escritorio (`.dmg`/`.msi`/`.deb`).

## Flujo

```mermaid
graph LR
    R["Revisión de diseño"] --> A
    A["Crear rama release/X.X.X"] --> B["Push a release/X.X.X"]
    B --> C["Tests + Release candidate"]
    C --> D["PR release/X.X.X → main"]
    D --> E["Merge"]
    E --> F["Release: tests + build + smoke test + tag + publish"]
```

Antes de crear la rama, se revisa el diseño de todo lo que entra en la release desde la etiqueta anterior: estructura, composición, valores por defecto silenciosos, errores, tests y fakes, nombres. Sus hallazgos se convierten en issues, primero los posibles bugs, y cada arreglo deja después una barrera que impide que vuelva (ver la regla en `AGENTS.md`). Un hallazgo no bloquea la release salvo que sea un bug que no debe publicarse.

1. **Crear la rama** `release/X.X.X` (donde `X.X.X` es la versión a publicar) desde `develop`. Primero, abrir un pull request a `develop` que ponga `version` en `integrations/herdr/herdr-plugin.toml` a `X.X.X`, y crear la rama cuando esté mergeado: Herdr instala y actualiza el plugin, y construye su tarjeta, desde la rama por defecto (`develop`), y la rama de release solo vuelve a `develop` cuando están dentro sus arreglos, así que una subida hecha solo en la rama de release llegaría tarde a los usuarios de Herdr. Después, en la rama, escribir la feature principal de la release en `.github/release-title` (ver [Título de la release](#titulo-de-la-release)) y sus notas en `.github/release-notes/X.X.X.md` y `X.X.X.es.md` (ver [Notas de la release](#notas-de-la-release)).
2. **Validar** — cada push a `release/**` dispara dos workflows, que sirven para iterar y corregir antes de abrir la PR:
      - `Tests` (`.github/workflows/tests.yml`), que corre `./gradlew test` en Linux y Windows y `./gradlew test koverVerify` en macOS, en una sola invocación de Gradle para calcular el grafo de tareas una vez. En paralelo, un job `Static analysis` en Linux corre `./gradlew detektAll detektBaselineCheck` y, en las pull requests, el ratchet contra el merge-base con la rama base (`RatchetTest`), y por eso ese job descarga el historial completo. Cuando falla `koverVerify`, el run sube los informes XML y HTML de Kover de todos los módulos como el artefacto `kover-reports-macos-latest` (se guarda 14 días), para encontrar las líneas sin cubrir. El mismo workflow corre también en cada pull request hacia `develop`, una rama `epic/**` o una rama `release/**`, y en cada push a `develop`, así que las regresiones se detectan antes de llegar a una rama de release, y un arreglo de una release se comprueba antes de entrar en ella. Las pull requests que solo cambian documentación (`docs/`, `openspec/`, `scripts/mkdocs/`, `.github/release-notes/`, `mkdocs.yml`, `requirements-docs.in`, `requirements-docs.txt` y ficheros Markdown en cualquier sitio) se saltan la suite de tests, porque ningún test lee esos ficheros. Las excepciones son `docs/guide/cli.md` y `docs/guide/cli.es.md`, que los tests comparan con la línea de comandos, así que editarlas ejecuta la suite; los pushes, los runs manuales y las releases siempre la corren. En cada pull request, un último job `Tests verdict` pasa cuando la suite pasó o se saltó por ese motivo, y es el check que exige `develop` (ver [Ramas](branching.md#mergear-en-develop)). Los dos jobs conservan la caché de configuración de Gradle entre runs, cifrada con el secreto del repositorio `GRADLE_ENCRYPTION_KEY`: los pushes a `develop` la guardan y el resto de runs la restauran, y un run sin el secreto (un fork) simplemente calcula el grafo de tareas desde cero.
      - `Release candidate` (`.github/workflows/release-candidate.yml`), que compila los instaladores de la versión del nombre de la rama y les pasa el [smoke test de la app empaquetada](#smoke-test-de-la-app-empaquetada). Nunca crea un tag, una release ni un manifiesto de paquete. En una rama `release/X.X.X` también falla cuando la `version` del manifiesto del plugin de Herdr no es `X.X.X`, indicando ambos valores. También se puede lanzar a mano desde la pestaña Actions en cualquier rama, indicando la versión a empaquetar; la comprobación de la versión del plugin solo corre en ramas `release/`.

      Un arreglo que necesita la release se hace en una rama desde `release/X.X.X` y vuelve a ella mediante una pull request; cuando están dentro los arreglos, la rama de release vuelve a `develop` con un merge (ver [Ramas de release](branching.md#ramas-de-release)).
3. **Abrir la PR** de `release/X.X.X` a `main` y revisarla como cualquier otra. Se mergea cuando `Tests` y `Release candidate` están en verde en el último commit de la rama: el [smoke test de la app empaquetada](#smoke-test-de-la-app-empaquetada) es lo que decide si la app instalada funciona, sin ensayo manual.
4. **Mergear** — al mergearse una PR cuya rama de origen matchea `release/*`, el workflow `Release` (`.github/workflows/release.yml`):
      1. valida la versión tomada del nombre de la rama (o del tag): debe ser `X.Y.Z` solo con dígitos; si no, el run falla antes de compilar nada,
      2. ejecuta la suite completa de tests sobre el commit de la release en Linux, macOS y Windows (`.github/workflows/test-suite.yml`, el mismo que usa `Tests`). Nada más corre hasta que pasa,
      3. compila los instaladores en macOS Apple Silicon, macOS Intel, Windows y Linux (`packageReleaseDmg`/`Msi`/`Deb`) pasando esa versión, con un token de solo lectura, y en paralelo, una vez en Linux, la herramienta de línea de comandos independiente (`:cli:distZip`, ver [Línea de comandos](../architecture/cli.md)), todo en `.github/workflows/package.yml`, el mismo que usa `Release candidate`. Los instaladores de macOS los compila `.github/workflows/macos-installer.yml`, que firma la app con el certificado Developer ID, renombra cada `.dmg` `Taxilane-X.X.X-<arch>.dmg` (`arm64`/`x64`, tomado de la arquitectura del propio runner), lo firma, lo notariza con Apple, le grapa el ticket y lo comprueba con Gatekeeper (ver [Firma y notarización en macOS](#firma-y-notarizacion-en-macos)). Cada instalador y `taxilane-X.X.X.zip` se guardan como artefactos del workflow,
      4. pasa el [smoke test de la app empaquetada](#smoke-test-de-la-app-empaquetada) a cada instalador (`.github/workflows/smoke-test.yml`). Todavía no existe nada público, y nada más corre hasta que pasa en todos los sistemas operativos, según el veredicto del job `Smoke test verdict` (ver [Cuando GitHub no tiene runner](#cuando-github-no-tiene-runner)),
      5. crea y pushea el tag `vX.X.X` sobre el commit de merge (la versión sale del nombre de la rama, no hay que escribirla dos veces) y crea el GitHub Release en modo **draft** con las notas de la release como cuerpo (ver [Notas de la release](#notas-de-la-release)) y el título `vX.X.X — <feature>` (la feature se lee de `.github/release-title`, ver [Título de la release](#titulo-de-la-release)); una sola vez,
      6. un job que solo tiene los permisos para firmar atestaciones (no hace checkout del repositorio ni ejecuta la build) genera una atestación de procedencia de build firmada para cada instalador y el zip (`actions/attest`). La release no se publica hasta que existen todas,
      7. con todas las atestaciones creadas, el único job con permiso de escritura en el repositorio genera `SHA256SUMS` con el checksum de cada asset, lo sube todo al draft y publica la release (saca el draft),
      8. regenera el Cask de Homebrew a partir de `.github/homebrew/taxilane.rb` con `.github/homebrew/render-cask.sh`, el mismo renderizado que instaló el smoke test, con la nueva versión y los checksums de los `.dmg` leídos de `SHA256SUMS`, y lo pushea al tap `CiroFeliu/homebrew-taxilane`. El Cask instala la app y enlaza su lanzador como el comando `taxilane`,
      9. regenera `bucket/taxilane.json` en el bucket `CiroFeliu/scoop-taxilane` a partir de `.github/scoop/taxilane.json` con `.github/scoop/render-manifest.sh`, el mismo renderizado que instaló el smoke test, con la nueva versión y el checksum del `.msi` leído de `SHA256SUMS`, y lo pushea,
      10. abre un pull request a `microsoft/winget-pkgs` que actualiza `CiroFeliu.Taxilane` al nuevo `.msi` con [`komac`](https://github.com/russellbanks/Komac), en una versión fija cuyo checksum verifica antes de ejecutarlo (ver [Actualizar komac](#actualizar-komac)). Mientras el paquete aún no está en `winget-pkgs`, el job deja un aviso y se lo salta en vez de fallar.

Los pasos 8, 9 y 10 se ejecutan en paralelo y son independientes: si uno falla, la release sigue publicada y los demás se ejecutan igualmente.

Todo el flujo desde el paso 4 ocurre en un único run de CI, sin intervención manual. La release se crea en draft y recién se publica al final porque una release ya publicada es inmutable para GitHub (rechaza nuevos assets) y porque escribir las notas una sola vez evita que se dupliquen si cada build del matrix las escribiera por su cuenta.

## Smoke test de la app empaquetada

La suite de tests ejecuta el código desde Gradle en una máquina configurada como la del desarrollador; el smoke test comprueba en cambio lo que descarga un usuario, instalado en un runner recién creado y arrancado como lo arranca el escritorio. Cada sistema operativo tiene su propio job y su script en `.github/smoke/`:

| Runner | Instala | Arranca la app | Después comprueba |
|---|---|---|---|
| macOS Apple Silicon e Intel | el `.dmg` en `/Applications` | con `open`, así que recibe el `PATH` mínimo del Dock | `taxilane` enlazado en el `bin` de Homebrew, los hooks instalados, el tour arrancado, y luego `taxilane new` desde una shell de login |
| Windows | el `.msi`, en silencio | con el `PATH` que una sesión nueva lee del registro | `taxilane.cmd` instalado y su carpeta añadida al `PATH` del usuario, los hooks instalados, y luego `taxilane new` con `taxilane.cmd` desde una sesión nueva |
| Linux | el `.deb`, en un runner sin la carpeta de menús del sistema `/etc/xdg/menus`, como en un servidor | como un usuario nuevo sin `~/.local/bin`, dos veces | el paquete instalado del todo; primero `taxilane` instalado en `~/.local/bin` pero fuera del `PATH`; tras reiniciar, disponible y con los hooks instalados; luego `taxilane new` desde una shell de login; después el paquete desinstalado, e instalado y desinstalado otra vez con las carpetas de menús que tiene un escritorio, añadiendo y quitando su entrada del menú de aplicaciones |

La app hace el trabajo en su modo smoke test: arrancada con `TAXILANE_SMOKE_TEST_REPORT=<fichero>`, no abre ninguna ventana y, con los mismos objetos que usan sus botones, instala el comando y los hooks de Claude Code, recorre el inicio del tour guiado y lo termina, añade el repositorio de ejemplo (`TAXILANE_SMOKE_TEST_REPOSITORY`) como proyecto con sus ficheros locales (`TAXILANE_SMOKE_TEST_LOCAL_FILES`), crea un worktree y comprueba los ficheros copiados. Escribe un informe JSON con cada paso y termina con un código distinto de cero si algún paso falló. Después, cada script compara el informe con lo que su máquina debería mostrar y comprueba los ficheros que copió `taxilane new` (un `.env.local` listado en el proyecto y un `config/local.json` declarado en el `.taxilane.json` del repositorio).

Después, cada script comprueba lo que la suite de tests no ve porque se ejecuta con un JDK:

- **La ventana** (`check-window.sh`). La app se arranca como lo hace un usuario, añadiendo `TAXILANE_SMOKE_TEST_WINDOW=<fichero>`. Cuando su ventana está visible y dibujada, escribe su versión en el fichero y se cierra. El job falla si tarda más de tres minutos, si la versión no es la del instalador o si el registro de diagnóstico tiene un error no controlado. En Linux la app se ejecuta con `xvfb-run`.
- **La instalación** (`check-doctor.sh`). `taxilane doctor` no puede tener ninguna comprobación fallida. Las herramientas que el runner no tiene, como Claude Code, no cuentan.
- **Los hooks** (`check-hooks.sh`). Los comandos de `SessionStart`, `Notification` y `Stop` se leen de la configuración de Claude Code y se ejecutan con la shell que usa Claude Code (`sh`, o Git Bash en Windows) como dentro de un panel de Herdr. Un `herdr` de pega apunta que llegan el inicio de la sesión, "te necesita" y "terminado", y así se comprueba también que la app instalada puede arrancar sus [comandos en segundo plano](../architecture/notifications.md#comandos-en-segundo-plano). Las reglas de trabajo tienen que salir por la salida estándar del hook, la única que lee Claude Code, y el registro de diagnóstico no puede tener un comando en segundo plano que no pudo arrancar. En Windows el de pega es un pequeño `herdr.exe` que compila el script.
- **La desinstalación** (`check-items.sh`), al final. `taxilane uninstall --yes` no puede dejar hooks, guías de los agentes, script de inicio de Gradle, comando `taxilane` ni `~/.taxilane`, ni su carpeta en el `PATH` de Windows, y al repetirlo no debe encontrar nada. Antes de desinstalar tiene que estar todo instalado, para comprobar de verdad que se borra.

Todos los sistemas operativos ejecutan los mismos `check-*.sh`, Windows con Git Bash, así que una comprobación añadida a uno de ellos llega a todos.
Solo se escribe por sistema lo que maneja la app instalada: `open-window.sh` y `run-uninstall.sh` en macOS y Linux, y `smoke-windows.ps1` en Windows, que arranca la app y `taxilane.cmd` con el `PATH` del registro.
`.github/tests/smoke-checks-test.sh` ejecuta esas comprobaciones con un `taxilane` simulado en los jobs de `Tests` de los tres sistemas, y falla cuando uno de ellos deja de ejecutar alguna. Nunca toca el `taxilane` ni la configuración de la máquina donde se ejecuta.

`smoke-windows.ps1` tiene una comprobación más antes de desinstalar: una instalación actualizada desde la 1.4.1.
Vuelve a poner el `taxilane.cmd` que escribía esa versión, sin el script de shell que necesita Git Bash, y marca como descartado el aviso que sugiere instalar los hooks.
Entonces `taxilane doctor` debe decir que el comando está incompleto, y la app, arrancada otra vez en su modo smoke test, debe sugerir la reparación (`hooks.repairSuggested` en su informe) y hacerla, tras lo cual los hooks deben ejecutarse en Git Bash.

Otros dos jobs instalan los manifiestos de los gestores de paquetes que la release va a publicar, renderizados por los mismos scripts a partir de los instaladores recién compilados, antes de publicar nada:

| Runner | Instala | Y comprueba |
|---|---|---|
| macOS Apple Silicon e Intel | el Cask de Homebrew, desde un tap local, con `brew install --cask` | que el Cask descarga el `.dmg` que la release publica para esa arquitectura, con su checksum; la app en `/Applications`; `taxilane --version` desde una shell de login; que `brew uninstall --cask` quita la app y el enlace `taxilane` y conserva los hooks, el script de init de Gradle y `~/.taxilane` que instaló `taxilane`; que, tras reinstalar, `brew uninstall --zap --cask` también los quita |
| Windows | el manifiesto de Scoop, con `scoop install` desde el fichero local, tras instalar Scoop | que el manifiesto descarga el `.msi` que la release publica, con su checksum; el acceso directo del menú Inicio; `taxilane --version` desde una sesión nueva sin Java en el `PATH`, en `cmd` y en Git Bash; que `scoop uninstall` quita la app, el comando, el acceso directo, y los hooks, el script de init de Gradle y `~/.taxilane` que instaló `taxilane` (el `pre_uninstall` del manifiesto ejecuta `taxilane uninstall --yes` solo en `scoop uninstall`, nunca en `scoop update`) |

Las URLs de descarga de la release aún no existen, así que cada script copia el instalador compilado en la caché de descargas del gestor de paquetes, donde este busca esa URL (`brew --cache --cask`, el `cache_path` de Scoop), y el gestor comprueba su checksum como haría con una descarga. winget no tiene smoke test: su manifiesto se genera a partir de la release publicada, e instala el mismo `.msi`.

Un fallo hace fallar su job con el paso o el fichero que falló. Cada job sube un artefacto `smoke-test-<runner>` (`smoke-test-homebrew-<runner>` y `smoke-test-scoop` para los manifiestos) con el informe, el log de la app y el del instalador o del gestor de paquetes, para diagnosticarlo. En el workflow `Release`, un fallo significa que no hay tag, ni release, ni atestación, ni manifiesto actualizado: se corrige en una nueva rama `release/` (o en la misma, antes de mergear) y se vuelve a lanzar la release.

### Fallos que se escapan a la app instalada

El smoke test sustituye a un ensayo manual, así que tiene que crecer con cada fallo que no detectó.
Cuando un bug solo aparece en la app instalada, su arreglo añade a `.github/smoke/` la comprobación que lo habría detectado, en cada sistema operativo al que afecta, y esa comprobación se ve fallar con una app empaquetada sin el arreglo.
Una herramienta que el runner no tiene se sustituye por una simulada, como hace `prepare-herdr.sh` con `herdr`.
Cuando la comprobación no se puede automatizar, el `design.md` del cambio dice por qué.

### Cuando GitHub no tiene runner

A veces GitHub se queda sin runners alojados de macOS Apple Silicon y cancela un job que nunca llegó a arrancar ("The job was not acquired by Runner of type hosted even after multiple attempts").
En el workflow `Release`, el job `Smoke test verdict` (`.github/smoke/smoke-verdict.sh`) lee los jobs del run y deja seguir la release en un único caso: el job del Cask de Homebrew en macOS Apple Silicon se canceló sin llegar a tener runner, y todos los demás jobs del smoke test pasaron.
El run muestra entonces un aviso de que el Cask no se probó en Apple Silicon. El job del Cask en Intel y el smoke test de la app en Apple Silicon sí se ejecutaron, así que solo queda sin comprobar la descarga arm64 del Cask.
Cualquier otro caso bloquea la release: un job que falló, un job cancelado después de arrancar en un runner, o cualquier otro job que se quedó sin runner.
`.github/smoke/smoke-verdict-test.sh` comprueba esos casos con las fixtures de `.github/smoke/fixtures/verdict/`, en el job `Static analysis`.

Como un job del smoke test puede aceptarse sin haber pasado, cada job posterior al veredicto declara su propia condición (`!cancelled()` y `result == 'success'` en cada job del que depende) en lugar de la que GitHub pone por defecto, que lo saltaría. Un job nuevo que se añada después del veredicto necesita lo mismo.
`Release candidate` no tiene veredicto: su job del smoke test se queda en rojo cuando GitHub no tuvo runner, ya que no bloquea nada.

Para probar el modo smoke test en local sin tocar tus propios ajustes, compila la app (`./gradlew :desktopApp:createReleaseDistributable -PappVersion=1.0.0`), prepara un repositorio con `.github/smoke/prepare-repository.sh <carpeta>` y ejecuta el lanzador con un home aislado: `JAVA_TOOL_OPTIONS=-Duser.home=<carpeta vacía>`, más las tres variables de arriba.

## Título de la release {#titulo-de-la-release}

Cada release lee su título de `.github/release-title`: la primera línea de ese fichero es la feature principal, y el workflow titula la release `vX.X.X — <feature>`. Por ejemplo, si la 0.9.0 trae soporte multirepo, se publica como `v0.9.0 — Multi-repo support`.

Escríbelo al crear la rama de release, en el mismo commit que sube la versión. Si el fichero está vacío o falta, el workflow vuelve al título simple `vX.X.X` y registra un warning, así que un título olvidado nunca bloquea una release — pero siempre merece una entrada en las notas de la release. El merge de vuelta de una rama de release a `develop` vacía el fichero, así que la siguiente release nunca hereda el título anterior.

## Notas de la release

Cada release tiene unas notas escritas a mano para quien la usa, en inglés y en español, en dos ficheros con el nombre de la versión: `.github/release-notes/X.X.X.md` y `.github/release-notes/X.X.X.es.md`. Escríbelas en la rama de release, en el mismo commit que `.github/release-title`, y revísalas en la pull request de la release. Que lleven el nombre de la versión evita que un olvido republique las notas de la release anterior, y la carpeta guarda el historial de todas las releases.

Los mismos ficheros construyen el [Historial de cambios](../changelog.md) del sitio de documentación, de la release más nueva a la más antigua, en el idioma de quien lo lee (en inglés cuando una release no tiene fichero en español). Se regenera en cada `mkdocs build` y `mkdocs serve` con el hook de `scripts/mkdocs/changelog_hook.py`, así que no hay página que actualizar a mano: `docs/changelog.md` y `docs/changelog.es.md` son generados y Git los ignora. Sus tests se ejecutan con `python3 -m unittest discover -s scripts/mkdocs`.

El workflow `Docs` (`.github/workflows/docs.yml`) ejecuta esos tests y `mkdocs build --strict` en cada pull request que toque `docs/`, `mkdocs.yml`, `requirements-docs.in`, `requirements-docs.txt`, `scripts/mkdocs/` o `.github/release-notes/`, incluidas las de release, así que un hook roto o un enlace roto hace fallar el check.

Cómo escribirlas:

- Describe qué cambia para quien usa Taxilane, en lenguaje llano: qué puede hacer ahora, qué funciona mejor, qué se ha corregido.
- Sin números de pull request, autores, nombres de ramas, nombres de clases internas ni nombres de cambios de OpenSpec.
- Breves: un encabezado por grupo (por ejemplo «What's new» y «Fixes»), una viñeta por cambio, la feature en negrita seguida de una o dos frases.
- El fichero en español dice lo mismo que el inglés; no es un resumen.
- Solo encabezados (`#` a `###`), viñetas (un nivel de anidamiento), párrafos, `**negrita**`, `` `código` ``, enlaces y URLs `https://` sueltas: la app pinta eso y muestra lo demás como texto plano.

Por ejemplo:

```markdown
## Novedades

- **Notas de la versión dentro de la app.** Pulsa el icono ⓘ del aviso de actualización para leer lo que trae una versión nueva, en tu idioma.

## Correcciones

- Eliminar un worktree en Windows ya no falla con rutas muy largas.
```

### Formato del cuerpo de la release

El workflow construye el cuerpo del GitHub Release con los dos ficheros: las notas en inglés visibles y las españolas en una sección «Español» plegada. Cada idioma va entre comentarios HTML, que GitHub no muestra:

```markdown
<!-- taxilane:notes:en -->

…contenido de X.X.X.md…

<!-- /taxilane:notes:en -->

<details>
<summary>Español</summary>

<!-- taxilane:notes:es -->

…contenido de X.X.X.es.md…

<!-- /taxilane:notes:es -->

</details>
```

La app de escritorio lee cada idioma entre sus marcadores para mostrar las notas en el aviso de actualización (ver [App de escritorio](../guide/desktop-app.md)), así que no cambies los marcadores sin cambiar la app. Las releases publicadas antes de este formato solo tienen las notas que genera GitHub; la app las muestra sin autores, enlaces a pull requests ni la línea «Full Changelog».

Si falta `X.X.X.md`, el workflow publica la release con las notas generadas por GitHub y registra un warning que nombra los ficheros que faltan, así que unas notas olvidadas nunca bloquean una release. Si solo falta `X.X.X.es.md`, el cuerpo lleva solo la sección en inglés y el workflow registra un warning; la app muestra entonces las notas en inglés a quien la use en español.

## Firma y notarización en macOS

Cada `.dmg` de macOS se firma con el certificado Developer ID Application del proyecto bajo el hardened runtime (permisos en `desktopApp/macos/entitlements.plist`), se notariza con `notarytool` usando una clave de API de App Store Connect y se le grapa el ticket, así que Gatekeeper lo abre sin avisos. Si falta un secreto o Apple rechaza la notarización, falla la build de macOS antes de crear ningún tag ni release: nunca se publica un instalador sin firmar. El run de `Release candidate` de una rama de release los compila igual, así que un problema de firma aparece antes del merge. Cuando Apple rechaza un envío, el job muestra el log de la notarización.

La build solo firma cuando recibe una identidad (`-PmacSigningIdentity=<nombre sin el prefijo "Developer ID Application: ">`, y `-PmacSigningKeychain=<ruta>` si el certificado no está en el llavero por defecto). Las builds locales y los tests siguen sin firmar y no necesitan nada.

El workflow lee cinco secretos de Actions:

- `MACOS_CERTIFICATE_P12`: el certificado con su clave privada, exportado desde Acceso a Llaveros como `.p12` y codificado en base64 (`base64 -i <fichero>.p12 | gh secret set MACOS_CERTIFICATE_P12 -R CiroFeliu/Taxilane`).
- `MACOS_CERTIFICATE_PASSWORD`: la contraseña elegida al exportar el `.p12`.
- `MACOS_NOTARY_KEY`: el contenido del fichero `.p8` de la clave de API de equipo de App Store Connect, creada con el rol Developer (`gh secret set MACOS_NOTARY_KEY -R CiroFeliu/Taxilane < AuthKey_<id>.p8`).
- `MACOS_NOTARY_KEY_ID` y `MACOS_NOTARY_ISSUER_ID`: el ID de la clave y el ID del emisor que muestra la página de claves de API de App Store Connect.

La identidad de firma se lee del certificado, así que el repositorio no guarda ningún nombre ni Team ID. Borra el `.p12` y el `.p8` locales en cuanto estén puestos los secretos.

Para comprobar la configuración sin publicar, lanza a mano el workflow `macOS installer` (`gh workflow run macos-installer.yml -R CiroFeliu/Taxilane -f version=X.Y.Z`): sube los dos `.dmg` firmados y notarizados como artefactos del workflow y no toca ninguna release, tag ni gestor de paquetes.

- **Renovar el certificado**: los certificados Developer ID duran cinco años. Antes de que caduque, crea uno nuevo en developer.apple.com a partir de un CSR de Acceso a Llaveros, expórtalo como `.p12` y sustituye `MACOS_CERTIFICATE_P12` y `MACOS_CERTIFICATE_PASSWORD`. Los instaladores ya publicados siguen abriéndose, porque sus firmas llevan sello de tiempo.
- **Rotar la clave de API**: crea una clave de equipo nueva en App Store Connect, sustituye `MACOS_NOTARY_KEY` y `MACOS_NOTARY_KEY_ID`, compruébalo con un run manual y después revoca la clave antigua.

## Gestores de paquetes de Windows

Preparación única por parte del mantenedor, antes de la primera release que ejecute los pasos 8 y 9 (hasta entonces esos jobs fallan sin afectar a la release):

1. Crear el repositorio público `CiroFeliu/scoop-taxilane` con una carpeta `bucket/` y un README con los comandos de instalación.
2. Crear un token fine-grained con `Contents: read and write` solo sobre ese repositorio y guardarlo como secreto `SCOOP_BUCKET_TOKEN`.
3. Enviar a mano la primera versión a winget con `wingetcreate new https://github.com/CiroFeliu/Taxilane/releases/download/v<versión>/Taxilane-<versión>.msi`, con el identificador `CiroFeliu.Taxilane` y `https://taxilane.dev/` como URL del paquete, y esperar a que se fusione (`komac update` solo puede actualizar un paquete existente; hasta entonces el job de la release se salta winget con un aviso).
4. Crear un token clásico con `public_repo` en la cuenta `CiroFeliu`, dueña del fork de `winget-pkgs` al que sube `komac`, y guardarlo como secreto `WINGET_TOKEN`.

El `.msi` declara un código de actualización fijo (`upgradeUuid` en `desktopApp/build.gradle.kts`), así que un `.msi` más nuevo reemplaza la versión instalada; no lo cambies. jpackage elimina `java.exe` del runtime incluido, así que `desktopApp/build.gradle.kts` lo copia de vuelta desde el JDK de la compilación tras `createRuntimeImage`: el comando `taxilane` de Scoop lo ejecuta.

El job de Scoop del [smoke test de la app empaquetada](#smoke-test-de-la-app-empaquetada) comprueba en cada release candidate que la estructura del `.msi` sigue coincidiendo con el manifiesto, así que una actualización de Compose Desktop o jpackage que la cambie falla ahí.

### Actualizar komac

`.github/winget/komac.sha256` guarda la versión de `komac` que usa la release, en el nombre de su archivo, y el checksum de ese archivo. `.github/winget/install-komac.sh` rechaza cualquier otro, y solo el paso que abre el pull request recibe `WINGET_TOKEN`, cuando el archivo ya está verificado.

Dependabot no lo actualiza. Para pasar a otra versión, lee sus [notas de versión e issues abiertas](https://github.com/russellbanks/Komac/releases), sustituye la línea por la que da su `SHA256SUMS` para `komac-X.Y.Z-x86_64-unknown-linux-gnu.tar.gz` (sin el `*` de delante del nombre) y abre un pull request. El job `winget tool` de `Release candidate` lo descarga y lo arranca antes de la siguiente release.

## Paquete de Linux

Los scripts de mantenimiento del `.deb` de jpackage añaden y quitan la entrada del menú de aplicaciones con `xdg-desktop-menu`, que falla en una máquina sin un `/etc/xdg/menus` escribible (servidores, contenedores mínimos). Compose no deja que la compilación le pase a jpackage sus propios scripts, así que las tareas de empaquetado Debian de `desktopApp/build.gradle.kts` reescriben el `.deb` compilado: cada línea de `xdg-desktop-menu` de `postinst` y `prerm` imprime un aviso en vez de hacer fallar la instalación o la desinstalación. La compilación falla si los scripts de jpackage dejan de tener esas líneas, así que una actualización de jpackage que los cambie no pasa desapercibida. La reescritura necesita `dpkg-deb`, que tienen Debian y Ubuntu.

## Checksums de la release

Cada release incluye un archivo `SHA256SUMS`. Para verificar una descarga: `shasum -a 256 -c SHA256SUMS --ignore-missing`.

## Procedencia de la build

Cada instalador y el zip del CLI tienen una atestación de procedencia de build firmada que los vincula al run del workflow de release y al commit desde el que se compilaron. Para verificar una descarga: `gh attestation verify Taxilane-X.X.X-arm64.dmg --repo CiroFeliu/Taxilane`. Las releases publicadas antes del cambio `release-provenance-strict-warnings` no tienen atestación.

## Acciones fijadas

Todas las acciones de los workflows, incluidas las de GitHub, se referencian por el SHA completo de su commit, con su versión en un comentario en la misma línea (`uses: actions/checkout@<sha> # v7.0.1`), porque una etiqueta se puede mover a otro código. Todos los `curl` aceptan solo HTTPS, también en las redirecciones (`--proto '=https'`).

Los workflows solo usan acciones de `actions/*` y `gradle/*`. Fijar una acción a un commit no fija lo que descarga ni las otras acciones que ejecuta, así que una herramienta de cualquier otro se descarga en una versión fija y se verifica con un checksum guardado en el repositorio, como hace el job de winget con `komac`.

- `.github/tests/workflow-supply-chain.sh` comprueba los commits y las descargas por HTTPS en cada pull request, en el job `Scope` del workflow `Tests`, y nombra el archivo y la línea que fallan. También se puede ejecutar en local, desde la raíz del repositorio.
- `.github/tests/action-publishers.sh` comprueba quién publica las acciones, en el mismo job. Aceptar a otro autor supone añadirlo ahí, con el motivo en el diseño del cambio.
- Una acción local debe estar en `.github/`, donde también se comprueban las acciones que usa.
- Para añadir una acción, lee el commit de su versión en su repositorio oficial con `git ls-remote --tags https://github.com/<owner>/<repo>`. Si la versión tiene una segunda línea terminada en `^{}`, el commit es ese.
- Dependabot (`.github/dependabot.yml`) propone las actualizaciones de todas las acciones en una pull request semanal, y cambia a la vez el commit y el comentario.
- Dependabot no da alertas de vulnerabilidad para las acciones fijadas por commit, así que no dejes esa pull request esperando.

## Versión del instalador

`compose.desktop.application.nativeDistributions.packageVersion` (en `desktopApp/build.gradle.kts`) lee la propiedad de Gradle `appVersion`:

```kotlin
packageVersion = (findProperty("appVersion") as String?) ?: "0.0.0"
```

- En CI siempre se pasa `-PappVersion=X.X.X` (extraído del tag o del nombre de la rama `release/X.X.X`), así que el instalador publicado siempre coincide con el tag.
- En builds locales (sin esa propiedad) cae al default `0.0.0`, que es también la versión que muestra la app (`BuildInfo.VERSION`, generado por la tarea `generateBuildInfo`, que se vuelve a ejecutar cada vez que cambia `appVersion`).
- La versión del bundle de macOS se deriva de ella con una única regla, `macBundleVersion` en `desktopApp/build.gradle.kts`: mayor + 1 (`0.9.0` → `1.9.0`, `1.4.0` → `2.4.0`). Siempre es válida para macOS, crece con la versión de la release y nunca colisiona. Los `.dmg` se nombran con la versión de la release, nunca con la del bundle.
- jpackage exige versiones estrictamente numéricas (`MAJOR.MINOR.PATCH`), no acepta sufijos como `-dev`. En macOS además el primer número tiene que ser mayor que cero, así que empaquetar en local (`packageDmg`, `createDistributable`) necesita una versión explícita, p. ej. `./gradlew :desktopApp:packageDmg -PappVersion=1.0.0`; `./gradlew :desktopApp:run` funciona con el default.

## Runbook del día de la release 1.0.0 (ShogunAi pasa a ser Taxilane)

El código de la 1.0.0 ya apunta a los nombres nuevos de los repositorios, así que tienen que existir antes de que se ejecute el workflow de release:

1. Mergea el cambio en `develop` y crea `release/1.0.0` como siempre.
2. Antes de mergear el pull request de la release, renombra en GitHub `CiroFeliu/ShogunAi` a `CiroFeliu/Taxilane`, `CiroFeliu/homebrew-shogunai` a `CiroFeliu/homebrew-taxilane` y `CiroFeliu/scoop-shogunai` a `CiroFeliu/scoop-taxilane`. Comprueba que `HOMEBREW_TAP_TOKEN` y `SCOOP_BUCKET_TOKEN` siguen incluyendo los repositorios renombrados.
3. Actualiza los remotos de los clones locales (`git remote set-url`) y, si hace falta, los ajustes de GitHub Pages.
4. Mergea el pull request de la release. Después, comprueba que el tap tiene `Casks/taxilane.rb` y `cask_renames.json` y no tiene `Casks/shogunai.rb`, y que el bucket tiene `taxilane.json` y `shogunai.json`.
5. Ensaya una actualización desde la ShogunAi anterior en una cuenta limpia con Homebrew, el `.dmg`, Scoop y el `.msi`: la carpeta se mueve, el comando `shogun` avisa y ejecuta `taxilane`, y `taxilane migrate` no deja nada.
6. Cuando se resuelva el envío pendiente de `CiroFeliu.ShogunAi` a winget, envía `CiroFeliu.Taxilane`.

Vuelta atrás: la release anterior de ShogunAi sigue funcionando por su cuenta, porque sus datos no se tocan hasta que Taxilane se ejecuta por primera vez. Quien vuelva atrás después del movimiento renombra `~/.taxilane` a `~/.shogunai`.

## Continuar una release que falló a medias

Cuando el workflow `Release` falla después de crear el tag, relánzalo con «Re-run failed jobs». No hace falta borrar el tag ni el borrador:

- Un tag `vX.X.X` que ya apunta al commit de la release se acepta. Si apunta a otro commit, el job falla y lo deja donde está: averigua cuál de los dos es el correcto antes de mover o borrar nada.
- Un borrador de release que ya existe para la versión se conserva, con su título y sus notas. Si no lo quieres, bórralo y relanza el propio job `create-release`, que también ejecuta los siguientes: si ese job ya pasó, «Re-run failed jobs» no lo vuelve a ejecutar y nada crearía el borrador.
- Si mueves o borras el tag para publicar otro commit, borra también el borrador. Un borrador no está atado a un commit, así que el nuevo run conservaría el título y las notas antiguos.
- Si la versión ya está publicada o tiene varias releases, el job falla sin cambiar ninguna.

De esto se encargan `.github/release/tag-release-commit.sh` y `.github/release/create-draft-release.sh`, y sus tests de `.github/tests/` se ejecutan en cada pull request, en el job `Scope` del workflow `Tests`.

## Vía manual (escape hatch)

El workflow `Release` también se dispara con un push de tag directo (`git tag vX.X.X && git push origin vX.X.X`), sin pasar por una rama `release/`. Útil para hotfixes puntuales, pero el flujo normal es el de ramas `release/*` descrito arriba.

## Por qué el tag no dispara el workflow por sí solo en el caso del merge

Si el job de merge pusheara el tag usando el `GITHUB_TOKEN` por defecto, GitHub **no** dispararía el `on: push: tags` del mismo workflow (restricción para evitar loops). Por eso el build y la publicación no dependen de ese re-trigger: corren en el mismo run que crea el tag, usando `needs` entre jobs.
