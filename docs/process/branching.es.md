# Ramas

De qué rama parte el trabajo y hacia dónde va su pull request.

## Ramas de larga duración

| Rama | Papel |
|---|---|
| `main` | Versiones publicadas. Solo se mergean en ella las ramas `release/X.X.X` (ver [Release](release.md)). |
| `develop` | Rama de integración: la próxima versión, siempre con los tests en verde. |
| `release/X.X.X` | La versión que se está preparando, cortada desde `develop` (ver más abajo y [Release](release.md)). |
| `epic/<nombre>` | Un esfuerzo grande formado por varios cambios que no deben llegar a `develop` uno a uno (ver más abajo). |

## Ramas de trabajo

Cada cambio se hace en su propia rama de corta duración, nombrada según su tipo: `feature/`, `fix/`, `chore/`, `docs/`. Parte de `develop` y vuelve a `develop` mediante una pull request.

Los cambios no triviales se planifican con OpenSpec antes de implementarse (ver [OpenSpec](openspec.md)).

## Mergear en develop

Dos pull requests pueden pasar sus checks por separado y romper `develop` juntas, por ejemplo cuando cada una añade una línea a un fichero que estaba a una línea de su tope de longitud. Por eso `develop` solo acepta una pull request que está al día y probada con lo que ya hay:

- Su rama debe contener el último commit de `develop`, y su check `Tests verdict` debe haber pasado en ese commit.
- `Tests verdict` es el último job del workflow `Tests`. Pasa cuando todos los jobs de la suite de tests pasaron, o cuando la suite se saltó porque la pull request solo cambia documentación (los ficheros que lista [Release](release.md)). Así que las pull requests de solo documentación también se pueden mergear, una vez al día.
- Cuando se mergea antes otra pull request, actualiza la tuya con **Update branch**, o `gh pr update-branch <número>`, que mergean `develop` en ella, y espera a que los checks vuelvan a correr. Nunca hagas rebase de una rama que ya está subida.
- Cambiar la rama base de una pull request, a mano o porque GitHub la redirige al borrarse su base, no vuelve a correr los checks, y su último veredicto se calculó contra la base anterior. Vuelve a lanzar el workflow `Tests` desde la pull request, o sube algo a ella, antes de mergear.
- Dependabot deja de hacer rebase de sus pull requests en cuanto otra persona sube algo a ellas, así que actualízalas con un comentario `@dependabot rebase`.
- El método de merge no cambia: los merges de vuelta de una release se mergean con un merge commit, como se explica abajo.
- La regla es un ruleset del repositorio solo sobre `develop`. Las pull requests hacia `epic/**`, `release/**` y `main` corren el mismo workflow `Tests`, pero la regla no las retiene; una épica queda retenida cuando vuelve a `develop`.
- Un administrador puede saltarse la regla desde una pull request, nunca con un push directo. Es para cuando GitHub no da máquina a un job, no para saltarse un test que falla.

## Actualizar una dependencia

Una build solo usa los jars, la distribución de Gradle y los paquetes de la documentación cuyo checksum está en el repositorio. Una actualización que no registra sus checksums falla en sus checks.

- **Dependencias y plugins de Gradle**: cambia la versión, ejecuta `scripts/update-dependency-checksums.py` e incluye `gradle/verification-metadata.xml` en el commit. Una ejecución en cualquier sistema registra los jars de todos. En el diff solo deberían aparecer las versiones que querías cambiar y las librerías que traen.
- **Pull requests de Gradle de Dependabot**: Dependabot no actualiza ese fichero. Comenta `@dependabot rebase`, ejecuta el comando en su rama y sube el resultado. Si después avanza `develop`, usa **Update branch**; si el fichero tiene conflictos, comenta `@dependabot recreate` y ejecuta el comando otra vez.
- **El wrapper de Gradle**: `distributionSha256Sum`, en `gradle/wrapper/gradle-wrapper.properties`, cambia con la versión. Dependabot actualiza los dos.
- **Herramientas de la documentación**: cambia `requirements-docs.in` y vuelve a generar `requirements-docs.txt` con el comando de abajo. Dependabot actualiza los dos.

```bash
uvx --python 3.13 --from pip-tools pip-compile --generate-hashes --strip-extras --output-file=requirements-docs.txt requirements-docs.in
```

Cuando dos pull requests cambian `gradle/verification-metadata.xml`, quédate en la segunda con la versión de `develop` y ejecuta el comando otra vez. Nunca lo mergees a mano.

Si una build dice que un checksum no coincide, o el comando dice que una versión ya registrada tiene otro checksum, no registres el nuevo: el fichero que se está sirviendo no es el que se usaba hasta ahora. Bórralo de la caché de Gradle y prueba otra vez; si sigue siendo distinto, averigua el motivo con los autores de la librería antes de seguir.

## Ramas de release

Una rama de release se corta desde `develop` y va a `main` cuando se publica la versión (ver [Release](release.md)).

- Un arreglo que necesita la release parte de `release/X.X.X` y vuelve a ella mediante una pull request con `--base release/X.X.X`, para que `develop` siga avanzando mientras se prepara la release.
- Después, la rama de release vuelve a `develop` con un merge: una rama desde `develop` mergea `release/X.X.X` y vuelve a `develop` mediante una pull request. Los conflictos se resuelven ahí, así que sus resoluciones nunca acaban en la rama de release ni en `main`.
- Ese merge de vuelta se hace en cuanto están dentro los arreglos de la release. Si llega algo más a la rama de release después, un segundo merge de vuelta tras publicar mergea la etiqueta `vX.X.X`, porque la rama de release se borra al mergear su pull request.
- Trae los arreglos con sus propios commits y las notas de la release, y vacía `.github/release-title` para que la siguiente release no herede el título. Nunca un rebase ni cherry-picks, que duplican commits y dejan las notas atrás.
- La pull request del merge de vuelta se mergea con «Create a merge commit», nunca con squash ni rebase, para que los commits de la release entren en la historia de `develop`.
- En los conflictos se queda el código de `develop`, salvo los propios arreglos; si tocan código, se vuelven a pasar los tests antes de mergear.

## Ramas épicas

Algunos esfuerzos abarcan varios cambios cuyos estados intermedios no deben llegar a `develop`, por ejemplo una reestructuración que solo tiene sentido cuando están hechos varios pasos. Se desarrollan en una rama épica, para que mientras tanto `develop` siga libre para mantenimiento y releases.

```mermaid
%%{init: {"gitGraph": {"mainBranchName": "develop"}}}%%
gitGraph
    commit
    branch epic
    branch step-1
    commit
    checkout epic
    merge step-1
    checkout develop
    commit id: "fix"
    checkout epic
    merge develop
    branch step-2
    commit
    checkout epic
    merge step-2
    checkout develop
    merge epic
```

1. **Crear** `epic/<nombre>` desde `develop`.
2. **Cada paso** es una rama de trabajo creada desde la rama épica, con su pull request hacia la rama épica. Cada paso se sigue planificando con su propio cambio de OpenSpec.
3. **Mantenerla al día**: mergear `develop` en la rama épica con regularidad, y siempre antes de mergear la épica de vuelta. Con merge, no con rebase, porque la rama es compartida y ya está subida.
4. **Cerrarla** con una pull request de la rama épica a `develop`, cuando el esfuerzo (o una parte estable y autocontenida de él) esté terminado.

El workflow `Tests` corre en cada pull request hacia una rama `epic/**`, igual que para `develop`, y de nuevo en la pull request del epic hacia `develop` mientras está abierta. Los push a la rama del epic no lo disparan, así que cada commit se prueba una sola vez, en su pull request. Para probar la rama del epic por sí sola, por ejemplo tras mergear `develop` en ella antes de que exista su pull request, lanza el workflow a mano desde la pestaña Actions (`workflow_dispatch`).
