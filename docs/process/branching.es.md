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
