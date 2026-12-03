# SPEC · Sincronización offline-first de RedSalud Andina

| | |
| --- | --- |
| Módulo | `redsalud-sincronizacion` (más `SincronizacionApi` en `redsalud-app`) |
| Requisito | RF-09 · Sesión 3: offline-first e idempotencia |
| Estado | Implementado |
| Reemplaza | La versión anterior de `/api/sync` (llave sin huella, respuesta `boolean`/`String`, outbox sin programar) |

## 1. Propósito

Los centros rurales trabajan sin conexión y, al reconectarse, envían en un **lote** los cambios clínicos que
hicieron. El servidor debe:

1. Aplicar cada lote **una sola vez**, aunque llegue repetido, después de un reinicio o a otra instancia.
2. Decir **exactamente qué pasó** con cada cambio, nunca solo "sí/no".
3. **No perder** ningún evento ni publicar eventos vacíos.
4. Resolver los conflictos **sin borrar información**: fusionar lo asistencial y rechazar lo crítico.

## 2. Lenguaje ubicuo

| Término | Significado | En el código |
| --- | --- | --- |
| Lote | Conjunto de cambios que un centro envía al reconectarse | `LoteSincronizacion` |
| Cambio | Nuevo valor de un campo de un recurso clínico | `CambioClinico` |
| Agregado | El recurso clínico que cambia (episodio, cupo, receta) | `EstadoClinico` |
| Llave de idempotencia | Identifica **el envío**; la genera el centro | `LlaveIdempotencia` |
| Huella | SHA-256 del contenido del lote; detecta una llave reutilizada | `Huella` |
| Versión base | Versión del agregado que el centro vio antes de editar sin conexión | `CambioClinico.versionBase` |
| Sello | Instante en que el centro hizo la edición (reloj del centro) | `CambioClinico.selladoEn` |
| Política | Forma de resolver un conflicto según el tipo de recurso | `PoliticaDeConflicto` |
| Bandeja de salida | Outbox: eventos guardados en la misma transacción que el cambio | `BandejaDeSalida` |

## 3. Contrato HTTP

`POST /api/sync`

| Cabecera | Obligatoria | Uso |
| --- | --- | --- |
| `Idempotency-Key` | Sí | Llave del envío (1 a 128 caracteres `A-Z a-z 0-9 . _ : -`) |
| `X-Actor`, `X-Rol` | Sí | Identidad del actor. Solo `MEDICO_RURAL` puede sincronizar (si no, 403 auditado; ver `docs/SPEC-acceso.md`) |
| `X-Centro` | Sí | Centro que envía; desempata la fusión |

```json
{
  "cambios": [
    { "agregadoId": "ep-1", "tipoRecurso": "NOTA_CLINICA", "campo": "notas",
      "valor": "Paciente estable", "versionBase": 0, "selladoEn": "2026-11-28T10:00:00Z" }
  ]
}
```

Respuesta de un lote procesado (idéntica en cada reintento; la cabecera `Idempotent-Replayed` dice si fue
repetido):

```json
{
  "llave": "lote-centro-3-0007",
  "resultados": [
    { "agregadoId": "ep-1", "campo": "notas", "estado": "APLICADO", "versionBase": 0, "versionResultante": 1 }
  ]
}
```

| Resultado (`ResultadoSincronizacion`) | HTTP | `Idempotent-Replayed` | Efectos |
| --- | --- | --- | --- |
| `Procesado` con al menos un cambio aceptado | **201** | `false` | Estados, llave y eventos guardados |
| `Procesado` con todos los cambios rechazados | **409** | `false` | Llave y eventos de rechazo guardados |
| `Repetido` | **200** (o 409 si el original fue 409) | `true` | Ninguno: misma respuesta que la primera vez |
| `LlaveReutilizada` | **422** | — | Ninguno |
| `Invalido` | **400** con `motivos` | — | Ninguno: ni llave ni eventos |
| `ReintentarMasTarde` | **409** + `Retry-After: 1` | — | Ninguno: otra petición ganó la carrera |

Cada cambio trae su propio `estado`:

| `EstadoCambio` | Significado |
| --- | --- |
| `APLICADO` | El valor entró y la versión subió en 1 |
| `FUSIONADO` | Había otro valor; ganó el más reciente y los dos quedan en auditoría |
| `SIN_CAMBIOS` | El valor ya era ese; no hay evento |
| `CONFLICTO_DE_VERSION` | Recurso crítico editado sobre una versión vieja; se rechaza |
| `TIPO_INCOMPATIBLE` | El agregado ya existe con otro tipo de recurso; se rechaza |

## 4. Reglas de negocio

**Validación (antes de tocar la base de datos)**

- **RN-01** La `Idempotency-Key` es obligatoria y cumple el formato de la sección 3.
- **RN-02** El lote trae entre 1 y 100 cambios. **Un lote vacío no se procesa**: no hay nada que sincronizar,
  y aceptarlo escondería un error del cliente.
- **RN-03** Cada cambio trae `agregadoId` y `campo` (1 a 64 caracteres), `tipoRecurso` conocido, `valor` no
  vacío (máximo 2000), `versionBase` ≥ 0 y `selladoEn`.
- **RN-04** Un mismo `(agregadoId, campo)` no se repite dentro del lote.
- **RN-05** `X-Centro` es obligatorio. Lo exige primero Acceso: sin centro, o si el rol no es `MEDICO_RURAL`,
  responde 403 y lo audita (AC-01 en `docs/SPEC-acceso.md`).
- **RN-06** Un lote inválido responde 400 con **todos** los motivos y no guarda nada; el centro lo corrige y
  puede reenviarlo con la misma llave.

**Idempotencia**

- **RN-07** La huella es el SHA-256 del contenido canónico del lote (centro y cambios en orden).
- **RN-08** Misma llave y misma huella: se devuelve la respuesta guardada, sin efectos.
- **RN-09** Misma llave y otra huella: 422. Nunca se devuelve la respuesta de otro lote.
- **RN-10** Estados, llave y eventos se guardan en **una sola transacción**: todo o nada.
- **RN-11** Si dos peticiones con la misma llave compiten, la base de datos deja pasar una (PRIMARY KEY) y la
  otra devuelve la respuesta ganadora, o `ReintentarMasTarde` si aún no está confirmada.

**Resolución de conflictos**

| Tipo de recurso | Política | Regla |
| --- | --- | --- |
| `CUPO`, `RECETA_FIRMADA` | `ConsistenciaFuerte` | **RN-12** `versionBase` debe ser igual a la versión actual; si no, `CONFLICTO_DE_VERSION` y el recurso no cambia |
| `NOTA_CLINICA`, `SIGNOS_VITALES` | `FusionPorCampo` | **RN-13** Gana el `selladoEn` más reciente; en empate, el `centroId` mayor (resultado determinista). Si los valores difieren, **los dos** van a auditoría |

- **RN-14** Si el valor entrante es igual al vigente: `SIN_CAMBIOS` y **ningún evento**.
- **RN-15** Cada cambio aceptado sube la versión del agregado en 1.
- **RN-16** El tipo de recurso de un agregado no cambia (`TIPO_INCOMPATIBLE`).

**Publicación y consumo**

- **RN-17** Una tarea programada (`@Scheduled`, cada `redsalud.sincronizacion.publicacion.pausa-ms`, 5 s por
  defecto) publica los eventos pendientes en orden de llegada.
- **RN-18** Primero publica y después marca `PUBLICADO`. Si publicar falla, el evento queda `PENDIENTE`, suma un
  intento y guarda el error: **al menos una vez**, nunca cero.
- **RN-19** Si falla un evento de un agregado, los siguientes de **ese** agregado esperan a la próxima pasada
  (orden por agregado); los de otros agregados siguen.
- **RN-20** El consumidor de Teleconsulta descarta duplicados con una tabla (`teleconsulta.evento_procesado`),
  no con memoria: sobrevive a reinicios.

## 5. Eventos

| Evento de dominio | Cuándo | Se publica como (`redsalud-comun`) | Lo escucha |
| --- | --- | --- | --- |
| `CambioAplicado` | Un valor entró | `CambioClinicoSincronizado` + `AccesoClinico(permitido=true)` | Teleconsulta, Auditoría |
| `ConflictoResuelto` | Dos valores distintos del mismo campo | `ValoresEnConflicto` | Auditoría |
| `CambioRechazado` | Recurso crítico desactualizado o tipo incompatible | `AccesoClinico(permitido=false)` | Auditoría |

`SIN_CAMBIOS` no produce eventos (RN-14) y un lote inválido tampoco (RN-06).

## 6. Arquitectura por capas

```
redsalud-app ─ entrada/SincronizacionApi      HTTP ⇄ casos de uso (traduce resultados a códigos)
redsalud-sincronizacion
├── dominio/          Java puro. Reglas, políticas, eventos. Sin Spring, sin JPA, sin null.
├── aplicacion/
│   ├── puertos/entrada   SincronizarLote, PublicarEventosPendientes (+ comandos y resultados)
│   ├── puertos/salida    RepositorioEstados, RegistroDeLlaves, BandejaDeSalida, PublicadorDeEventos, UnidadDeTrabajo
│   ├── validacion        ValidadorDeSolicitud → Validacion<LoteSincronizacion>
│   └── servicios         Orquestan: validar → transacción → dominio → guardar
└── infraestructura/
    ├── persistencia      Entidades JPA y adaptadores (las entidades NO son el modelo de dominio)
    ├── mensajeria        Traduce eventos de dominio a eventos de redsalud-comun
    ├── programacion      PublicacionProgramada (@Scheduled)
    └── configuracion     Ensambla los beans y la transacción
```

**Regla de dependencias** (la verifica `CapasSincronizacionTest` con ArchUnit):

- `dominio` no depende de `aplicacion`, `infraestructura`, Spring, Jakarta ni Jackson.
- `aplicacion` no depende de `infraestructura`, Spring, Jakarta ni Jackson.
- Solo `infraestructura` conoce los frameworks.

## 7. Principios y patrones

| Principio / patrón | Dónde se aplica |
| --- | --- |
| **Arquitectura hexagonal** (puertos y adaptadores) | `aplicacion/puertos` y `infraestructura/*`. Cambiar H2 por Aurora o el publicador por SQS es otro adaptador |
| **DDD táctico** | Value objects (`LlaveIdempotencia`, `Huella`, `ValorSellado`), agregado `EstadoClinico`, eventos de dominio, lenguaje ubicuo |
| **Strategy** | `PoliticaDeConflicto` con `ConsistenciaFuerte` y `FusionPorCampo`; `TipoRecurso` elige la estrategia |
| **Transactional Outbox** | `BandejaDeSalida` + `PublicarEventosPendientesService` + `PublicacionProgramada` |
| **Idempotent Consumer** | `ConsumidorCambiosClinicos` con `teleconsulta.evento_procesado` |
| **Resultado tipado** (errores como valores) | `ResultadoSincronizacion`, `Decision`, `Validacion` son `sealed`; el `switch` del controlador es exhaustivo: si se agrega un caso, no compila hasta tratarlo |
| **SRP** | Validar, decidir, persistir, publicar y traducir a HTTP viven en clases distintas |
| **OCP** | Un nuevo tipo de recurso solo elige una política existente o agrega una estrategia |
| **DIP** | Los servicios dependen de interfaces (puertos), no de JPA ni de Spring |
| **Programación funcional** | Records inmutables, funciones puras en el dominio (`ProcesadorDeLote`, políticas), `Optional` en vez de `null`, `Stream` para transformar, sin estado compartido mutable |
| **Fail fast** | Las invariantes se validan en el constructor de cada record del dominio |

## 8. Convenciones de código

1. **Nombres del negocio**, en español, que se lean como frases: `politica.decidir(estado, cambio)`,
   `resultado.todosRechazados()`.
2. **Inmutabilidad por defecto**: `record`, `List.copyOf`, `Map.copyOf`. Un cambio de estado devuelve un objeto nuevo.
3. **Nunca `null`** en el dominio ni en la aplicación: `Optional` para la ausencia, listas vacías para "nada".
4. **Las excepciones son para lo inesperado** (base de datos caída, carrera). Lo esperado (lote inválido,
   conflicto, repetido) es un **valor** del resultado.
5. **Sin `String` mágicos** para estados: `enum` y tipos `sealed`.
6. **Métodos cortos**, un nivel de abstracción por método; los servicios orquestan, el dominio decide.
7. **El tiempo y los ids se inyectan** (`Clock`, `Supplier<String>`): el dominio es determinista y probable.
8. **Comentarios que explican el porqué**, no el qué.
9. **Pruebas con nombre de regla**: `@DisplayName("RN-14 · …")`.

## 9. Persistencia (migración `V8__sincronizacion_por_capas.sql`)

| Tabla | Clave | Contenido |
| --- | --- | --- |
| `sincronizacion.llave_idempotencia` | `clave` | Huella y fecha de procesamiento |
| `sincronizacion.llave_resultado` | `(clave, orden)` | El resultado de cada cambio, para repetir la respuesta exacta |
| `sincronizacion.estado_clinico` | `agregado_id` | Tipo, versión de negocio y `bloqueo` (bloqueo optimista de JPA) |
| `sincronizacion.estado_campo` | `(agregado_id, nombre)` | Valor vigente de cada campo con su sello y centro |
| `sincronizacion.evento_saliente` | `id` | Outbox: tipo, JSON, estado, intentos, último error |
| `teleconsulta.evento_procesado` | `evento_id` | Deduplicación persistente del consumidor |

La migración elimina `sincronizacion.llave` y `teleconsulta.outbox`, que quedan reemplazadas.

## 10. Configuración

| Propiedad | Defecto | Pruebas |
| --- | --- | --- |
| `redsalud.sincronizacion.publicacion.pausa-ms` | 5000 | 3600000 (las pruebas publican a mano) |
| `redsalud.sincronizacion.publicacion.lote` | 100 | 100 |

## 11. Criterios de aceptación

| Criterio | Prueba |
| --- | --- |
| El mismo lote dos veces: 201 y 200, mismo cuerpo, un solo cambio aplicado | `EsqueletoTest.elMismoLoteDosVecesSeAplicaUnaSolaVez` |
| Lote vacío o sin cuerpo: 400, sin llave ni eventos | `EsqueletoTest.unLoteVacioSeRechazaSinGuardarNada`, `ValidadorDeSolicitudTest` |
| Llave reutilizada con otro contenido: 422 | `EsqueletoTest.unaLlaveReutilizadaConOtroLoteDa422`, `SincronizarLoteServiceTest` |
| Cupo editado sobre versión vieja: 409 y auditoría con `permitido=false` | `EsqueletoTest.unCupoDesactualizadoSeRechazaYSeAudita`, `ConsistenciaFuerteTest` |
| Notas en orden alterado: gana la más reciente y se auditan las dos | `EsqueletoTest.lasNotasSeFusionanYAuditanAmbosValores`, `FusionPorCampoTest` |
| Valor repetido: `SIN_CAMBIOS` y ningún evento | `ProcesadorDeLoteTest` |
| Carrera con la misma llave: una sola aplicación | `SincronizarLoteServiceTest` |
| Outbox: si publicar falla, queda pendiente y sale después, en orden por agregado | `PublicarEventosPendientesServiceTest` |
| La publicación corre sola por `@Scheduled` | `PublicacionProgramadaTest` |
| Consumidor idempotente con tabla | `EsqueletoTest.elConsumidorDescartaUnEventoRepetido` |
| Las capas respetan la regla de dependencias | `CapasSincronizacionTest` |

## 12. Fuera de alcance

- Publicar en SQS real: hoy el adaptador publica eventos de Spring dentro del proceso. SQS sería otro
  `PublicadorDeEventos`, sin tocar dominio ni aplicación.
- Limpiar llaves antiguas (TTL) y eventos ya publicados.
- Base persistente: en H2 en memoria todo se pierde al reiniciar; en Aurora/PostgreSQL las reglas RN-08 y
  RN-11 se cumplen también entre reinicios porque viven en tablas.
