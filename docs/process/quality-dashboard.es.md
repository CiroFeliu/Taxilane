# Panel de calidad

Las cifras de calidad del código de Taxilane (cobertura, duplicación, complejidad, issues) se publican en [SonarQube Cloud](https://sonarcloud.io/project/overview?id=CiroFeliu_Taxilane) después de cada cambio en `develop`, para poder seguir su evolución en el tiempo.

## Qué es y qué no es

- Es un **historial**: el panel guarda un análisis por cada push a `develop` y muestra cómo se mueve cada cifra de uno al siguiente.
- Es **solo informativo**: su quality gate nunca hace fallar el workflow, no es un check obligatorio, y ni las pull requests, ni los merges, ni las releases esperan por él. No lo añadas a la protección de ramas.
- Las **barreras** que frenan la deuda nueva están en otra parte: los tests de arquitectura, las reglas de cobertura de Kover (`./gradlew koverVerify`) y detekt con baselines que solo encogen. Cuando el panel y una barrera no coinciden, cuenta la barrera.

## Qué muestra

- **Cobertura por módulo** (`core`, `cli`, `desktopApp`), leída de los mismos informes XML de Kover que miden las reglas de cobertura, generados en la misma ejecución.
  El análisis se ejecuta en Linux y las reglas de cobertura se comprueban en macOS: el código que depende del sistema operativo lo recibe como parámetro, así que la suite cubre los caminos de todos los sistemas en cualquiera de los dos.
  Su comando de Gradle se ejecuta con una pantalla virtual (`xvfb-run`), así que las pruebas de extremo a extremo de la app de escritorio llegan al mismo código que en macOS, y los informes son iguales en ambos salvo las pocas líneas de la app de escritorio que solo pasan a macOS sus manejadores de Acerca de, Ajustes y Salir y su escucha de reapertura o le piden el Dock, que Linux no tiene, y una rama de la app de escritorio cuya cobertura depende de los tiempos de las pruebas de extremo a extremo.
  El código que Kover deja fuera de sus reglas (los composables de la app de escritorio, el punto de entrada de `cli`) puede contar igualmente como líneas por cubrir en el panel, así que la cifra de un módulo allí puede ser menor que la de `koverVerify`.
- **Duplicación, complejidad y tamaño**, medidos por SonarQube Cloud sobre el código de producción.
- **Issues** encontrados por el perfil de calidad de Kotlin del proyecto (ver [Perfil de calidad](#perfil-de-calidad)).
- **Hallazgos de detekt** en el código de producción y de test, incluidos los aceptados en una baseline, que aparecen como issues externos del motor `detekt`.
  Las baselines guardan más de mil, así que son la mayoría de los issues abiertos: su número solo debería bajar.
  Se gestionan en detekt, no en el panel: desaparecen cuando se arregla el código.

El código de test (`src/test`, `src/testFixtures` de `core`, `src/e2eTest` de `cli`) se analiza como código de test, no como código de producción sin cubrir. El código generado (`build/generated/**`, como el `BuildInfo` de `core`) queda fuera.

Las tablas de traducción de la app de escritorio (`desktopApp/src/main/kotlin/dev/taxilane/ui/i18n/`) y la ayuda de la CLI (`cli/src/main/kotlin/dev/taxilane/cli/CliHelp.kt`) quedan fuera solo de la medida de duplicación (`sonar.cpd.exclusions` en el `build.gradle.kts` raíz).
Son datos puros, el mismo motivo por el que están exentas del límite de longitud de fichero: el detector de duplicados ignora el texto de los literales, así que las tablas en inglés y en español y las entradas de la ayuda parecen copias unas de otras.
Siguen contando para el tamaño, los issues y la cobertura.

Además del Kotlin de los módulos, el análisis incluye los scripts de build de Gradle y todo lo que hay en `.github/`: workflows, plantillas de issues y los scripts de empaquetado y de smoke test (YAML, shell, PowerShell, Ruby y JSON).
Esos ficheros cuentan para los issues, como un paso inseguro de un workflow, y para el tamaño.
`.github/` queda fuera de la medida de cobertura (`sonar.coverage.exclusions` en el `build.gradle.kts` raíz), porque ningún informe de Kover puede cubrir un script.

## Periodo de código nuevo

SonarQube Cloud juzga el código nuevo aparte del resto, y su quality gate solo mira el código nuevo.
El periodo de código nuevo del proyecto es **Previous version**: vuelve a empezar cuando llega un análisis con una versión distinta.

- La versión que se envía (`sonar.projectVersion`) es la de `integrations/herdr/herdr-plugin.toml`, el único sitio de `develop` que declara la versión de la app.
- Se sube en `develop` justo antes de cortar una rama de release (ver [Release](release.md)), así que el código nuevo es lo que se ha fusionado desde entonces, para la siguiente versión.

## Cómo se ejecuta el análisis

El workflow `Quality` (`.github/workflows/quality.yml`) se ejecuta en cada push a `develop` (incluidos los merges de pull requests) y se puede lanzar a mano desde la pestaña Actions (**Quality** → **Run workflow**, sobre `develop`).

- Un job de Linux descarga el historial completo (SonarQube Cloud lo necesita para el blame y el periodo de código nuevo) y ejecuta `xvfb-run -a ./gradlew detektAll koverXmlReport sonar koverVerify --continue -Ptaxilane.detektFullReports=true`: detekt, los tests, el informe XML de Kover de cada módulo, la subida a SonarQube Cloud y las reglas de cobertura.
  Un módulo por debajo de sus reglas en Linux hace fallar la ejecución después de la subida, así que un camino exclusivo de macOS que no recibe el sistema como parámetro aparece como una ejecución roja de `Quality` en `develop`; como cualquier otro fallo de este workflow, nunca bloquea un cambio.
- `taxilane.detektFullReports` hace que detekt ignore las baselines, acepte cualquier hallazgo y escriba las rutas relativas a cada módulo, que es como las busca SonarQube Cloud.
  Sin ella, los informes de detekt dejan fuera los hallazgos de la baseline, así que el build no pasa ningún informe de detekt al análisis.
  La comprobación de detekt de las pull requests no la usa nunca.
- `sonar` se ejecuta después de detekt, pero no depende de él: si detekt se rompe en un módulo, el análisis se publica sin ese informe y la ejecución falla después.
- El scanner sube el informe y termina sin esperar al quality gate, así que un gate fallido no puede hacer fallar el job.
- Si llega otro push mientras un análisis está en marcha, el que está en marcha se cancela y solo se analiza el último commit.
- Nunca se ejecuta para pull requests, vengan de donde vengan, ni para otras ramas, así que ningún secreto del análisis queda al alcance de código de una pull request. Una ejecución lanzada a mano en otra rama se salta el job.
- En un fork, el job se salta. Cuando el secreto `SONAR_TOKEN` no está configurado, el job registra que falta el token y se salta el análisis sin fallar.

## Comprobación de la configuración en las pull requests

Si no, una propiedad del análisis rota solo aparecería después del merge, cuando falla la ejecución de `Quality` en `develop`.
El workflow `Sonar configuration` (`.github/workflows/sonar-config.yml`) la detecta en la propia pull request.

- Se ejecuta en las pull requests a `develop` o a una rama `epic/**` que cambian un `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/`, `buildSrc/`, `integrations/herdr/herdr-plugin.toml`, `quality.yml` o el propio workflow.
- Ejecuta el plugin de Gradle de SonarQube con `sonar.scanner.internal.dumpToFile`, que escribe la configuración que recibiría el scanner y se detiene antes de contactar con SonarQube Cloud, y después `sonarConfigCheck`, que falla listando cada ruta de `sonar.sources` o `sonar.tests` que no existe, cuando el análisis no lleva una versión `X.Y.Z` o cuando un módulo no pasa ningún informe de detekt.
- No necesita ningún secreto ni ve nunca `SONAR_TOKEN`; las URL del servidor y de la API apuntan a una dirección local inalcanzable, así que no puede llegar a SonarQube Cloud haga lo que haga el plugin.
- No es un check obligatorio, porque solo se ejecuta en las pull requests que tocan esos ficheros.

Para ejecutarlo en local:

```bash
./gradlew sonar sonarConfigCheck -x test -x koverXmlReport -Ptaxilane.detektFullReports=true "-Dsonar.scanner.internal.dumpToFile=$PWD/build/sonar/scanner.properties" -Dsonar.host.url=http://127.0.0.1:9 -Dsonar.scanner.apiBaseUrl=http://127.0.0.1:9
```

## Configuración inicial

Solo el maintainer puede hacer estos pasos, en SonarQube Cloud y en la configuración del repositorio:

1. **Organización**: entra en SonarQube Cloud con GitHub e importa la cuenta de GitHub `CiroFeliu` como organización, en el plan gratuito para proyectos de código abierto.
2. **Proyecto**: analiza el repositorio `CiroFeliu/Taxilane` como proyecto nuevo. Comprueba que la clave de proyecto y la de organización que muestra SonarQube Cloud coinciden con `sonar.projectKey` y `sonar.organization` en el `build.gradle.kts` raíz, y cambia el build si no coinciden.
3. **Rama principal**: comprueba en la página **Branches** del proyecto que la rama principal es `develop` (SonarQube Cloud toma la rama por defecto de GitHub al importar), y renómbrala allí si no lo es. SonarQube Cloud solo guarda el historial completo de la rama principal, y `main` solo recibe releases.
4. **Método de análisis**: en **Administration** → **Analysis Method**, desactiva **Automatic Analysis**. El análisis se ejecuta desde CI, que es la única forma de incluir la cobertura.
5. **Perfil de calidad**: deja el proyecto con el perfil de Kotlin por defecto, **Sonar way core**, y comprueba que sigue sin activar las reglas de la lista de [abajo](#perfil-de-calidad).
6. **Token**: crea un token de acceso personal en **My Account** → **Security**, usado solo para esto, y guárdalo como secreto del repositorio `SONAR_TOKEN` (**Settings** → **Secrets and variables** → **Actions**). El token permite lo mismo que la cuenta del maintainer, así que regenéralo si alguna vez se filtra. No lo escribas en ningún otro sitio.
7. Lanza el workflow `Quality` a mano sobre `develop`, o espera al siguiente push, y comprueba que el análisis aparece en el panel.

## Perfil de calidad

El proyecto usa el perfil de Kotlin por defecto de SonarQube Cloud, **Sonar way core**, sin perfil propio.
No activa ninguna de las reglas que ya impone una barrera del build, así que el mismo hallazgo no cuenta dos veces como deuda.
Pasar a **Sonar way extended** o **Sonar way comprehensive** traería algunas de vuelta (`kotlin:S3776` en los dos, `kotlin:S107` en comprehensive): un perfil que extienda uno de ellos tiene que desactivar estas reglas:

| Regla de SonarQube Cloud | Ya la impone |
|---|---|
| `kotlin:S107` Functions should not have too many parameters | `LongParameterList` de detekt |
| `kotlin:S138` Functions should not have too many lines of code | `LongMethod` de detekt |
| `kotlin:S3776` Cognitive Complexity of functions should not be too high | `CyclomaticComplexMethod` de detekt |
| `kotlin:S104` Files should not have too many lines of code | `LargeClass` de detekt y el límite de longitud de fichero de los tests de arquitectura |

`TooManyFunctions`, `UnsafeCallOnNullableType` y `ThrowsCount` de detekt no tienen equivalente entre las reglas de Kotlin de SonarQube Cloud, así que no hay nada que desactivar por ellas.
La complejidad y la duplicación son medidas, no reglas: siguen en el panel sea cual sea el perfil.

## Siguientes pasos

- **CodeScene Community**: una edición gratuita para proyectos de código abierto que lee el historial de Git mediante una GitHub App y muestra hotspots (ficheros que cambian a menudo y son complejos) y tendencias de salud del código. Complementaría a SonarQube Cloud con una vista de comportamiento, a costa de un segundo panel; instalarla es decisión del maintainer.
