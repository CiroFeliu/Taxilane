# Pull requests

Cómo se escribe la descripción de un pull request, para features, fixes y releases.

## Reglas para cualquier pull request

- La descripción cuenta qué hace el pull request y cómo se comprobó, en tercera persona.
- No es una lista de tareas para quien revisa: nada de «antes de fusionar, haz…» ni casillas para quien fusiona.
- El título es una frase en imperativo, en inglés, como un mensaje de commit: `Show the agent's state under its icon in compact rows`.
- La primera línea es `Closes #<n>` cuando el pull request viene de un issue y su base es `develop`.
- Cuando su base es una épica o una rama `release/X.X.X`, la primera línea es `Part of #<n>`: GitHub solo cierra issues desde pull requests fusionados en `develop`, así que el issue se cierra a mano cuando la épica o la vuelta de la release llegan a `develop`.
- Las secciones van en el orden de abajo, con encabezados `##`. Una sección sin nada que decir se omite, no se deja vacía.
- Una frase por línea en las listas, y el motivo junto a todo lo que se deja fuera.

## Feature

```markdown
Closes #<n>

<Una o dos frases: qué puede hacer ahora quien usa Taxilane que antes no podía.>

## What changes

- <Cada comportamiento visible, uno por línea.>
- <Movimientos internos que conviene saber: ficheros partidos, topes bajados, puertos nuevos.>

Plan and decisions: `openspec/changes/archive/<fecha>-<nombre>/`.

## Deviations

- <En qué se aparta el pull request del issue o del plan, y por qué.>

## Review

- <Qué encontró `code-review` y cómo se arregló cada hallazgo.>
- Left out: <el hallazgo> — <por qué>.

## Checks

- <Los comandos ejecutados: `./gradlew test koverVerify detekt detektBaselineCheck`, el ratchet contra la base, `mkdocs build --strict`.>
- <Qué se comprobó a mano, y qué no y por qué.>

## Follow-ups

- <Qué deja el cambio para después, y dónde está apuntado (el roadmap, un issue).>
```

## Fix

```markdown
Closes #<n>

<Qué fallaba, tal como lo veía quien usa Taxilane, y su causa, en dos o tres frases.>

## What changes

- <El arreglo, un comportamiento por línea.>

## Barrier

- <El test de regresión, visto fallar antes del arreglo.>
- <Qué impide que el problema vuelva: un test de arquitectura, una regla de detekt, un test de contrato, un tope. Si no hay ninguno, por qué.>

## Review

- <Como en una feature.>

## Checks

- <Como en una feature.>
```

Un fix de una línea puede omitir los encabezados: el párrafo inicial, la barrera y las comprobaciones en tres párrafos cortos.

## Release

```markdown
Release X.Y.Z, titled **vX.Y.Z — <titular>**.

<Un párrafo con lo más destacado, con las palabras de las notas de la release.>

## On top of develop

- <Lo que la rama de release añade a `develop`: el título y las notas, los arreglos hechos en la rama (con sus pull requests), un merge de `main` si lo hay.>

## Checks

- <Las ejecuciones de `Tests` y `Release candidate`, el ensayo en una cuenta limpia y la revisión de diseño, cuando estén hechos; lo que no se hizo y por qué.>

## Known and left out

- <Lo que la release publica a sabiendas sin terminar, o un paso que fallará y por qué.>

Merging publishes the release: tag, notarized installers, Homebrew, Scoop and winget.
```

La vuelta de una rama de release a `develop` sigue el formato de una feature, y dice que se fusiona con un merge commit (ver [Ramas](branching.md#ramas-de-release)).
