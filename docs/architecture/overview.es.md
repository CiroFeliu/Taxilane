# Visión general

Taxilane es una aplicación de **escritorio Kotlin/JVM** construida con **Compose Multiplatform** (Compose Desktop), más la herramienta de línea de comandos `taxilane`.

## Módulos

Hay tres módulos de Gradle:

| Módulo | Qué contiene | Depende de |
|---|---|---|
| **`core`** | El dominio (modelos, puertos, casos de uso) y la infraestructura que implementa sus puertos: procesos, ficheros, el catálogo JSON y las preferencias. Kotlin/JVM puro, sin Compose ni AWT. | Corrutinas, `kotlinx.serialization` |
| **`desktopApp`** | La aplicación de escritorio: UI Compose (pantallas y ViewModels), `AppContainer`, el punto de entrada y `AwtClipboardWriter`, la única implementación de un puerto que necesita el toolkit de escritorio. | `core`, `cli`, Compose Desktop |
| **`cli`** | El comando `taxilane`: el parsing de argumentos y sus comandos (worktrees, entorno, providers y hooks de agentes; ver la [referencia de la línea de comandos](../guide/cli.md)) sobre `core`. El lanzador de la app de escritorio lo ejecuta cuando recibe argumentos. | `core` |

`core` existe para que un segundo frontal —la herramienta de línea de comandos `taxilane`— pueda ejecutar los mismos casos de uso sin arrastrar la UI de escritorio. Los paquetes no cambiaron al extraerlo (`dev.taxilane.domain…`, `dev.taxilane.infrastructure…`); lo que mantiene la UI fuera de `core` es el límite del módulo. Los dobles de prueba viven en los test fixtures de `core`, compartidos por los tests de todos los módulos.

El `build.gradle.kts` raíz fija la política del compilador para todos los módulos Kotlin, incluidos los que se añadan más adelante: cualquier aviso del compilador hace fallar la build, tanto en el código de producción como en los tests y los test fixtures, así que un aviso se arregla en el cambio que lo introduce. Los tests y los test fixtures hacen opt-in de `kotlinx.coroutines.ExperimentalCoroutinesApi`, porque usan a propósito las APIs de tiempo virtual; el código de producción sigue necesitando un opt-in explícito.

!!! note "Por qué ahora un módulo `core`"
    El módulo `shared` vacío de la plantilla se eliminó en la primera iteración porque solo la app de escritorio lo iba a usar (ver [decisiones de diseño](../decisions/index.md)). Eso cambió con el CLI `taxilane`, un segundo target real, y `core` se extrajo en el cambio `extract-core-module` (`openspec/changes/archive/`).

## Capas

```
core/src/main/kotlin/dev/taxilane/
├── domain/           # modelos, puertos y casos de uso — sin dependencias de infraestructura
│   ├── model/        # ProjectConfig, Worktree, WorktreeStatus, RepositoryProvisioning, WorktreeEnvironment, modelos de los providers, WorktreeError…
│   ├── executor/     # puertos ShellCommandExecutor y ClipboardWriter + CommandResult
│   ├── io/           # puertos: FileManager, ProjectRepository, preferencias, RepositoryProvisioningSource,
│   │                 #   EnvironmentStateStore, PortProbe, AndroidSdk, AppleSimulators, KmpTestWiring,
│   │                 #   HerdrClient, HerdrConfigSource, OrcaClient, OrcaWorkspaceStore, HerdrAppClient, GitHubClient,
│   │                 #   GradleDaemonSource, DerivedDataSource
│   └── usecase/      # worktrees (crear, listar, provisionar, eliminar, reparar, limpiar, estado, vista general),
│                     #   entorno y puertos, providers (Gradle, emulador, simulador, Xcode), Herdr, Orca
├── engine/           # TaxilaneEngine: el único cableado de los casos de uso, compartido por la app y la CLI
└── infrastructure/   # implementaciones concretas de los puertos de dominio, y hostEnginePorts
core/build/generated/buildInfo/  # BuildInfo.VERSION, compartido por la app y el CLI

desktopApp/src/main/kotlin/dev/taxilane/
├── infrastructure/   # AwtClipboardWriter
├── ui/               # pantallas Compose, ViewModels y navegación
├── AppContainer.kt   # construye el motor para la UI y guarda los estados de la UI, sin DI framework
└── main.kt           # punto de entrada: ejecuta el CLI con argumentos, abre la ventana sin ellos

cli/src/main/kotlin/dev/taxilane/cli/
├── CliCommand.kt     # el CliCommand sellado
├── CliArguments.kt   # parseArguments: pasa cada comando a su parser (*Arguments.kt, *Command.kt)
├── TaxilaneCli.kt      # ejecuta cada comando sobre los casos de uso del motor
└── Main.kt           # punto de entrada independiente (runTaxilane)
```

### Un único grafo de composición

`TaxilaneEngine` (`core`, paquete `engine`) es el único sitio donde se cablean los casos de uso entre sí. Recibe `EnginePorts`, una data class con cada puerto que necesitan los casos de uso compartidos y sin valores por defecto, así que un puerto olvidado es un error de compilación y no una función desactivada en silencio, y `EngineOptions` (reloj, pausas y la `WorktreeEnvironmentCache` opcional, y dónde informar de un diagnóstico: el registro de la app de escritorio o la salida de error de la línea de comandos). Expone ya cableados los casos de uso de la máquina (resolución del entorno, pools de recursos, dispositivos, simuladores, emuladores, la app headless, el turno de escritorio, dispositivos físicos, Gradle, Maven, Compose, DerivedData, multirepos, detección de agentes) y, mediante `project(config)`, un `ProjectEngine` con los que reciben un `ProjectConfig` (listar, crear, provisionar, eliminar, limpiar, ramas); los que piden la aprobación de un repositorio la reciben en cada llamada.

`hostEnginePorts` (`infrastructure`) elige la implementación real de cada puerto para un entorno de host, una sola vez para las dos superficies. Las dos elecciones que difieren entre ellas son sus parámetros: la app de escritorio comparte las lecturas del estado de los emuladores entre sus paneles (`SharedDeviceStatesAndroidSdk`) y la línea de comandos no, y cada una indica a los dispositivos físicos desde qué carpeta localizar el SDK de Android (el directorio de trabajo de la CLI, el home de la app). La app además pasa una `WorktreeEnvironmentCache`, que la CLI, un comando por proceso, no necesita. Los tests construyen el motor con `fakeEnginePorts(...)` y `fakeEngineOptions(...)` de los test fixtures de `core`.

El dominio se define en términos de **puertos** (interfaces) y no conoce `ProcessBuilder` ni `java.nio.file` directamente; eso permite sustituir cada puerto por un doble de prueba (`FakeShellCommandExecutor`, `FakeFileManager`) en los tests de casos de uso, sin tocar disco ni lanzar procesos reales.

## Reglas que comprueba el build

Los tests de `core/src/test/kotlin/dev/taxilane/architecture/` leen los fuentes de los tres módulos en cada ejecución de los tests y fallan, indicando fichero y línea, cuando se rompe una de estas reglas:

| Paquete de `core` | Puede importar del proyecto |
|---|---|
| `domain.model` | nada |
| `domain.executor` | nada |
| `domain.io` | `domain.model`, `domain.executor` |
| `domain.usecase` | `domain.model`, `domain.executor`, `domain.io` |
| `infrastructure` | `domain.model`, `domain.executor`, `domain.io` |
| `engine` | `domain.model`, `domain.executor`, `domain.io`, `domain.usecase` |

- **El dominio no toca el sistema**: nada de `java.io.File`, `java.nio.file`, `kotlin.io.path`, `System.getProperty`, `ProcessBuilder` ni `Runtime` en `domain/`.
- **Raíces de composición**: en la app de escritorio, solo `main.kt` y `AppContainer.kt` usan infraestructura, y `runTaxilane` es lo único que usa de la CLI; en la CLI, solo `Main.kt` y `TaxilaneCli.kt` usan infraestructura.
- **Sin comentarios** en ningún fuente Kotlin ni script de Gradle.
- **Sin caracteres invisibles**: ningún carácter invisible literal (controles bidireccionales como U+202E, caracteres de anchura cero, la marca de orden de bytes, selectores de variación, letras en blanco como U+3164, separadores de línea) en ningún fuente Kotlin ni script de Gradle; los tests que necesitan uno lo escriben como escape (`\u202E`), para que un diff muestre lo que dice el código. Solo `PrintableText.kt` decide qué caracteres son invisibles.
- **Los nombres y rutas de un multirepo se muestran escapados**: en el CLI y en la app de escritorio, ningún texto incluye el nombre, la carpeta, la ruta de la declaración o la carpeta de worktrees de un `multirepo` sin `shownName` o `printable`.
- **Los comandos declarados se muestran escapados**: en el CLI y en la app de escritorio, ningún texto que muestre lo que declara un repositorio incluye sus comandos posteriores a la creación o de sus pools sin `ShellQuoting.shownCommand`.
- **Comandos como argv**: nada de `Runtime.exec`, y ningún intérprete de shell nombrado como comando.
- **Longitud de fichero**: ningún fichero de producción de más de 400 líneas, salvo los que están directamente en una carpeta exenta entera porque solo contiene datos que crecen con cada funcionalidad (las tablas de traducción de la app de escritorio en `ui/i18n`).
- **Los modelos de worktree no nombran runners ni plataformas**: `Worktree`, `WorktreeRemoval`, `ProvisionedFiles` y `CleanupReport` no tienen ninguna propiedad que nombre un runner, un proveedor o la plataforma que hay detrás, ni en su nombre ni en su tipo. Las palabras salen de los propios enums de runners, proveedores y stacks del dominio, así que un runner nuevo queda comprobado sin tocar la regla.
- **Los runners se construyen en el motor**: una clase que implementa el puerto `AgentRunner` solo se construye en el paquete `engine` de `core`. Fuera de `core`, el código tampoco construye el lanzador de agentes de un runner ni sus casos de uso de apertura: abre a través de un runner de `AgentRunnerFactory`, así que una opción añadida ahí llega a la línea de comandos y a la app. La regla no tiene lista de excepciones.
- **El detector de agentes se construye en el motor**: `DetectRunningAgentsUseCase` solo se construye en el paquete `engine` de `core`, así que todos los comandos y la app conocen los mismos runners. La regla no tiene lista de excepciones.
- **Los constructores de los casos de uso no tienen valores por defecto**: una dependencia olvidada es un error de compilación, no una función desactivada en silencio.
- **El motor se monta sin valores por defecto**: lo mismo para `TaxilaneEngine`, `EnginePorts`, `EngineOptions`, `OrcaDeviceLookups` (los dispositivos que se muestran en Orca) y cada lanzador y runner de agentes, así que una composición no puede olvidar un puerto, a dónde van los diagnósticos, un dispositivo o si un runner toma el foco. Los pocos valores por defecto que son correctos en todas partes (el reloj, las pausas, los intervalos de sondeo, las comparaciones de rutas) están en `ENGINE_DEFAULT_EXCEPTIONS` con su número.
- **Los casos de uso solo lanzan errores tipados**: un `throw` que construye una excepción construye un miembro de una jerarquía de errores sellada de `core`, y ningún caso de uso llama a `error`, `check` ni `require`.
- **Los casos de uso no descartan fallos**: ningún caso de uso llama a `runSuspendCatching` como una sentencia cuyo resultado nadie lee. Los pasos opcionales que ya lo hacían están listados con su número en `DISCARDED_FAILURE_EXCEPTIONS`.
- **El texto del código está en inglés**: nada de texto en español en los literales de cadena del código de producción y de los fixtures de test, fuera de las tablas de traducción.
- **El fake antiguo del gestor de ficheros solo pierde usuarios**: el número de tests que usan `FakeFileManager` tiene un tope que solo baja; los tests nuevos usan `InMemoryFileManager`.
- **Movimientos atómicos solo en el helper compartido**: ningún código de producción usa `ATOMIC_MOVE` fuera de `AtomicWrite.kt`, así que toda escritura atómica limpia su fichero temporal tras un fallo de la misma forma. La regla no tiene lista de excepciones.
- **La ruta de la configuración de Herdr en un solo sitio**: solo `HerdrConfigFile.kt` construye la ruta del `config.toml` de Herdr o nombra `HERDR_CONFIG_PATH`; todo lo demás la toma del puerto `HerdrConfigSource`. La regla no tiene lista de excepciones.
- **Sin reloj del sistema en la línea de comandos**: ningún código de producción de `cli` usa `currentTimeMillis`, así que el tiempo transcurrido se mide con un `TimeSource`, que no cambia al atrasar el reloj del sistema. La regla no tiene lista de excepciones.
- **El sistema como parámetro**: el código de producción de la app de escritorio solo lee `isMacOs` como valor por defecto de un parámetro o como argumento; una función que depende del sistema lo recibe como parámetro con `isMacOs` por defecto, así que los tests cubren el camino de cada sistema y el informe de cobertura es el mismo en macOS y en Linux. Las excepciones son composables, que la cobertura no cuenta, listadas con su número de líneas en `SYSTEM_BRANCH_EXCEPTIONS`.
- **Las páginas que leen los tests ejecutan la suite**: los ficheros de documentación nombrados en tests que leen el repositorio (desde el directorio de trabajo o su padre) son los que `.github/tests/docs-only.sh` lista como que ejecutan la suite de tests, y entradas de la tarea `test` de su módulo, así que una pull request que solo edita uno de ellos no puede saltarse el test que lo comprueba ni recibir su resultado de la caché. Esos tests nombran cada página con su ruta completa.
- **Los ficheros que leen los tests son entradas de su tarea**: todo fichero del repositorio que un test nombra y abre con una ruta relativa está declarado dentro de la tarea de Gradle que ejecuta el test, con su ruta completa desde la raíz del repositorio, así que editarlo vuelve a ejecutar el test en lugar de reutilizar un resultado de la caché. La regla no ve las carpetas que se listan, las plantillas ni las rutas que vienen de una variable o de un helper: esas se declaran a mano. La regla no tiene lista de excepciones.

Parte del código existente aún no cumple las reglas del sistema, las shells, la longitud, los modelos de worktree, los valores por defecto de los casos de uso y del motor, los errores tipados y los fallos descartados. Cada caso está en una lista de excepciones en `ArchitectureExceptions.kt`, que debe coincidir exactamente con el código: un caso nuevo falla, y también una entrada que ya no corresponde a nada, así que las listas solo pueden encoger.
Un fichero por encima del límite de longitud tiene un tope igual a su longitud, y ese tope nunca se sube: un cambio que necesita sitio en él mueve antes código a ficheros nuevos.
Un fichero con tope que queda más de 10 líneas por debajo de él falla hasta que el tope se baja a su longitud, así que los topes siguen a los ficheros hacia abajo.
En una pull request, una comprobación compara los topes con los del merge-base entre el cambio y su rama base, y falla cuando uno se ha subido o añadido.
Lo que la rama base endurece después no cuenta hasta que el cambio la mergea; a partir de entonces, conservar el valor antiguo falla.
La misma comprobación falla cuando crece el número de parámetros con valor por defecto de un caso de uso o de una clase del motor, el de fallos descartados de un fichero o el tope de usuarios del fake antiguo.
Una carpeta exenta falla en cuanto ninguno de sus ficheros pasa del límite.

## Análisis estático

detekt analiza todos los módulos con resolución de tipos en el job `Static analysis` del workflow Tests, en Linux, con la configuración de `config/detekt/detekt.yml`.
Los hallazgos que existían al adoptarlo están en una baseline por módulo y source set (`<módulo>/detekt-baseline-<sourceSet>.xml`).
Un hallazgo nuevo hace fallar el build, y también una entrada de la baseline que ya no corresponde a ningún hallazgo, así que las baselines describen exactamente el código actual.
En una pull request, la misma comprobación que la de los topes falla cuando una baseline ha ganado una entrada: las baselines solo pueden encoger.
El formato no se comprueba.

## Fakes comprobados contra los adaptadores reales

Un fake en el que se apoyan los tests del dominio pasa la misma batería de contrato que el adaptador al que sustituye, en `core/src/test/kotlin/dev/taxilane/contract/`.
`InMemoryFileManager` y `NioFileManager` sobre una carpeta temporal pasan los mismos escenarios del gestor de ficheros, y `FakeGitRepositories` y git real en un repositorio temporal dan las mismas respuestas a los comandos de git que el fake modela.
El fake guarda un único árbol de carpetas, ficheros y enlaces, así que un test no puede montar un estado que el disco nunca podría tener, y el fake de git falla ante un comando que no modela en lugar de responder éxito.

Ver el detalle de cada capa:

- [Capa de dominio](domain.md)
- [Capa de infraestructura](infrastructure.md)
- [Capa de UI](ui.md)
- [Línea de comandos](cli.md)
