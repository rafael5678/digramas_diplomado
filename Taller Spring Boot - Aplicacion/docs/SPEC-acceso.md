# SPEC · Control de acceso de RedSalud Andina (RBAC + ABAC)

| | |
| --- | --- |
| Módulo | `redsalud-acceso` (política) + `EntradaApi` / `SincronizacionApi` (cumplimiento) |
| Requisito | RF-01 · y el acceso de RF-02 a RF-10 |
| Estado | Implementado |
| Reemplaza | `AccesoService.resolver`, que solo exigía las cabeceras y dejaba a cualquier rol hacer cualquier cosa |

## 1. Propósito

Cada petición responde dos preguntas antes de tocar un dato clínico:

1. **¿El rol tiene este permiso?** (RBAC: control por rol)
2. **¿Sobre ESTE recurso?** (ABAC: control por atributos: centro, red, paciente, relación clínica)

Si alguna dice que no: **403** y el intento queda en **Auditoría** (`AccesoClinico` con `permitido=false`).

## 2. Tabla de roles

| Rol | Qué puede hacer | Qué debe denegar (`403` + Auditoría) | Atributo (ABAC) |
| --- | --- | --- | --- |
| `MEDICO_RURAL` | Reservar cupos (`RF-02`), adjuntar exámenes (`RF-04`), sincronizar modo degradado (`RF-09`), leer historial (`RF-06`) | Firmar recetas, consultar auditoría | **AC-01** Solo sobre su `centroId` |
| `ESPECIALISTA` | Cerrar episodio/videoconsulta (`RF-03`), firmar receta (`RF-05`), leer historial (`RF-06`) | Reservar cupos como centro rural | **AC-02** Relación clínica con el paciente o el cupo |
| `GESTOR_RED` | Seguimiento de interconsultas (`RF-07`) y reportes/indicadores (`RF-10`) | 100 % denegado en lectura de historial clínico y recetas | **AC-03** Red asignada |
| `AUDITOR` | Consultar reporte de auditoría (`RF-08`) | Cualquier escritura clínica (agenda, episodio, receta) | — |
| `PACIENTE` | Participar en su teleconsulta (`RF-03`) | 100 % denegado en historial, agenda de terceros, recetas, reportes | **AC-04** Solo su propio `pacienteId` |

La matriz es una **lista blanca** (`MatrizDePermisos`): lo que no está permitido está denegado. Por eso
"100 % denegado" se cumple sin escribir una prohibición por cada caso.

## 3. Endpoints y la acción que exigen

| Endpoint | Acción | Requisito | Atributos que reúne la API |
| --- | --- | --- | --- |
| `POST /api/agenda/cupos/{id}/reservas` | `RESERVAR_CUPO` | RF-02 | Centro del cuerpo (o el del médico) |
| `POST /api/teleconsulta/episodios/{id}/cierre` | `CERRAR_EPISODIO` | RF-03 | Especialista del cupo del episodio |
| `GET /api/teleconsulta/episodios/{id}` | `PARTICIPAR_TELECONSULTA` | RF-03 | Paciente del cupo del episodio |
| `POST /api/teleconsulta/episodios/{id}/examenes` | `ADJUNTAR_EXAMEN` | RF-04 | Centro desde el que se reservó el cupo |
| `POST /api/recetas` | `FIRMAR_RECETA` | RF-05 | Especialista del cupo del episodio |
| `GET /api/historial/{pacienteId}` | `LEER_HISTORIAL` | RF-06 | Centros y especialistas del paciente |
| `GET /api/interconsultas/{cupoId}` | `SEGUIR_INTERCONSULTAS` | RF-07 | Red del despliegue |
| `GET /api/auditoria` | `CONSULTAR_AUDITORIA` | RF-08 | — |
| `POST /api/sync` | `SINCRONIZAR` | RF-09 | Centro del médico |
| `GET /api/reportes` | `CONSULTAR_REPORTES` | RF-10 | Red del despliegue |

## 4. Reglas

**Identidad**

- **AC-00** `X-Actor` es obligatorio y `X-Rol` debe ser uno de los cinco roles. Si no: 403 auditado (antes,
  Spring respondía 400 sin dejar rastro).

**Por atributo** (se evalúan solo si el rol tiene el permiso)

- **AC-01** El `MEDICO_RURAL` debe enviar `X-Centro`, y el recurso debe ser de su centro. Si no se sabe de qué
  centro es el recurso (un paciente nuevo), se permite.
- **AC-02** El `ESPECIALISTA` solo actúa si es el especialista del cupo (cierre, receta) o atiende al paciente
  en algún cupo (historial). Si no se puede demostrar la relación, se deniega.
- **AC-03** El `GESTOR_RED` debe enviar `X-Red` y el recurso debe ser de esa red.
- **AC-04** El `PACIENTE` solo accede a lo que es suyo. Si no se sabe de quién es, se deniega.
- **AC-05** Al cerrar un episodio que ya existe manda su propio cupo: el `cupoId` del cuerpo se ignora, para
  que nadie cierre un episodio ajeno enviando el id de un cupo propio.

**Auditoría**

- **AC-06** Toda negación publica `AccesoClinico(actor, "acceso:<ACCION>", "denegado:<regla>: <motivo>", false)`
  **antes** de responder 403.

## 5. Arquitectura

```
Petición → EntradaApi (PUNTO DE CUMPLIMIENTO)
             1. Identidad.de(cabeceras)       → Actor
             2. reúne atributos               → Agenda, Teleconsulta (PUNTOS DE INFORMACIÓN)
             3. acceso.autorizar(...)         → PoliticaDeAcceso (PUNTO DE DECISIÓN)
                   ├─ MatrizDePermisos        (RBAC)
                   └─ ReglasDeAtributo        (ABAC: AC-01 a AC-04)
                Denegada → AccesoClinico(false) + 403
             4. delega en el módulo dueño
```

- `acceso.politica` es **Java puro** y funcional: `PoliticaDeAcceso.autorizar` es una función pura que
  devuelve `Autorizacion` (`sealed`: `Permitida` | `Denegada(motivo, regla)`).
- La API decide QUÉ atributos importan para cada endpoint; la política decide QUÉ HACER con ellos.
- Acceso no depende de ningún otro módulo (FronterasTest sigue pasando): los atributos le llegan como datos.

## 6. Principios y patrones

| Principio / patrón | Dónde |
| --- | --- |
| **Lista blanca / mínimo privilegio** | `MatrizDePermisos`: solo lo explícitamente permitido |
| **Separación decisión / cumplimiento** | `PoliticaDeAcceso` decide; `AccesoService` + la API hacen cumplir |
| **Resultado tipado** | `Autorizacion` es `sealed`; el motivo y la regla viajan hasta Auditoría |
| **OCP** | Un rol nuevo obliga a completar el `switch` de `ReglasDeAtributo` (no compila si falta) |
| **Funciones puras** | Matriz y reglas sin estado ni efectos; se prueban sin Spring |
| **Fail closed** | Si falta un atributo necesario (relación, paciente, centro del médico, red), se deniega |

## 7. Simplificaciones del esqueleto

- La identidad llega en cabeceras (`X-Actor`, `X-Rol`, `X-Centro`, `X-Red`). En producción vendría en un
  token OIDC firmado; solo cambiaría `Identidad` / `AccesoService.resolver`.
- La red del despliegue es una propiedad (`redsalud.red.id`, por defecto `red-andina`): hoy hay una sola red.
- La relación especialista–paciente se deduce de los cupos de Agenda (migración `V9` guarda paciente y
  centro de cada reserva). No hay un registro de "equipo tratante".

## 8. Criterios de aceptación

| Criterio | Prueba |
| --- | --- |
| Las 50 combinaciones rol × acción coinciden con la tabla | `PoliticaDeAccesoTest.tablaCompleta` |
| Gestor y paciente: 100 % denegados en historial y recetas | `PoliticaDeAccesoTest.denegacionesTotales`, `AutorizacionTest.gestorNoLeeHistorialNiRecetas` |
| Paciente denegado en historial, agenda, recetas y reportes | `AutorizacionTest.pacienteDenegadoEnTodoLoAjeno` |
| Auditor consulta pero no escribe | `AutorizacionTest.auditorSoloConsulta` |
| Especialista no reserva cupos | `AutorizacionTest.especialistaNoReserva` |
| AC-01 centro del médico (reserva y examen) | `AutorizacionTest.medicoSoloSuCentro`, `examenSoloDesdeSuCentro` |
| AC-02 relación clínica (receta, historial) | `AutorizacionTest.especialistaConRelacionClinica` |
| AC-05 no se cierra un episodio ajeno | `AutorizacionTest.noSeCierraUnEpisodioAjeno` |
| AC-03 red del gestor | `AutorizacionTest.gestorSoloSuRed` |
| AC-04 paciente solo lo suyo | `AutorizacionTest.pacienteSoloLaSuya` |
| AC-00 / AC-06 identidad inválida: 403 auditado | `AutorizacionTest.identidadInvalida` |
