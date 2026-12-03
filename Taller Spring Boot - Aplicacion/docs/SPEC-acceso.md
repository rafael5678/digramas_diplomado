# SPEC · Control de acceso de RedSalud Andina (RBAC + ABAC)

| | |
| --- | --- |
| Módulo | `redsalud-acceso` (política) + `redsalud-app/entrada` (`SeguridadJwtConfig`, `Identidad`, `EntradaApi`, `SincronizacionApi`, `ErroresApi`) |
| Requisito | RF-01 · y el acceso de RF-02 a RF-10 |
| Estado | Implementado (modo `cabeceras` local/pruebas y modo `jwt` producción con OAuth2 Resource Server) |
| Reemplaza | `AccesoService.resolver` sin política RBAC/ABAC ni validación JWT en la frontera HTTP |

## 1. Propósito

Cada petición pasa primero por el filtro HTTP de seguridad (`SeguridadJwtConfig`) y luego por la política de dominio antes de tocar un dato clínico:

0. **¿La petición está autenticada?** (solo en modo producción `redsalud.seguridad.modo=jwt`): exige un token `Authorization: Bearer <JWT>` firmado por el emisor configurado (`COGNITO_ISSUER_URI`). Si falta o es inválido: **401** (`WWW-Authenticate: Bearer`) y el intento queda en **Auditoría** (`AccesoClinico` con `permitido=false`). En modo `cabeceras` (desarrollo/pruebas), la frontera HTTP permite el paso hacia `Identidad` y `AccesoService`.
1. **¿El rol tiene este permiso?** (RBAC: control por rol)
2. **¿Sobre ESTE recurso?** (ABAC: control por atributos: centro, red, paciente, relación clínica)

Si la identidad, el rol o el atributo fallan: **403** y el intento queda en **Auditoría** (`AccesoClinico` con `permitido=false`).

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

En modo producción (`redsalud.seguridad.modo=jwt`), todos los endpoints bajo `/api/**` requieren autenticación mediante `Authorization: Bearer <JWT>`. Únicamente `/`, `/index.html` y `/actuator/health` están declarados con `permitAll()` en `SeguridadJwtConfig` (nota: `spring-boot-starter-actuator` aún no está incorporado en `redsalud-app/pom.xml`, por lo que `/actuator/health` actúa como regla preventiva de seguridad y hoy responde `404` si se invoca).

## 4. Reglas

**Modos de seguridad e Identidad (`SeguridadJwtConfig` + `Identidad` + AC-00)**

- **Modos (`redsalud.seguridad.modo`)**:
  - `jwt` (perfil `prod` en `application-prod.yml`): activa Spring Security `STATELESS` con CSRF deshabilitado y OAuth2 Resource Server (`spring.security.oauth2.resourceserver.jwt.issuer-uri: ${COGNITO_ISSUER_URI}`). Toda petición a `/api/**` debe incluir `Authorization: Bearer <JWT>` válido (firma RS256, `exp`, emisor/JWKS).
  - `cabeceras` (valor por defecto en `application.yml` para desarrollo local con H2 y pruebas `AutorizacionTest`/`EsqueletoTest`): configura `anyRequest().permitAll()` en la frontera HTTP para que `Identidad.de` lea las cabeceras `X-Actor`, `X-Rol`, `X-Centro` y `X-Red`.
- **Conversión de autoridades (`SeguridadJwtConfig.cognitoJwtConverter()`)**: lee los claims `custom:rol` y `cognito:groups` del JWT y los convierte en autoridades `ROLE_<ROL>` (en mayúsculas y sin blancos) dentro del `JwtAuthenticationToken`. `@EnableMethodSecurity` está habilitado en `SeguridadJwtConfig`.
- **Extracción de claims e identidad (`Identidad.de(acceso, cabeceras)`)**: cuando el `SecurityContextHolder` contiene un `JwtAuthenticationToken`, extrae:
  - `sub` → `actorId`
  - `custom:rol` (prioritario si no es nulo/vacío) o el primer elemento de `cognito:groups` (fallback) → `rol`
  - `custom:centro` → `centroId`
  - `custom:red` → `redId`
  y delega en `AccesoService.resolver(actorId, rol, centroId, redId)`.
- **Anti-suplantación estricto en modo `jwt`**: cuando hay un `JwtAuthenticationToken` en el contexto de seguridad, `Identidad.de` **ignora por completo** las cabeceras `X-Actor`, `X-Rol`, `X-Centro` y `X-Red`. Así, aunque un cliente envíe un JWT válido de `PACIENTE` junto con `X-Rol: ESPECIALISTA`, la identidad resuelta sigue siendo `PACIENTE` y la petición es rechazada con `403`.
- **AC-00** El `actorId` es obligatorio y el `rol` debe ser uno de los cinco roles conocidos (`MEDICO_RURAL`, `ESPECIALISTA`, `GESTOR_RED`, `AUDITOR`, `PACIENTE`). Si un JWT válido omite `sub` o no trae un rol válido (ni `custom:rol` ni `cognito:groups`), o si en modo `cabeceras` falta `X-Actor` / `X-Rol` inválido, `AccesoService.resolver` audita el fallo y responde `403` vía `ErroresApi` (antes, Spring respondía `400` sin dejar rastro).

**Por atributo** (se evalúan solo si el rol tiene el permiso)

- **AC-01** El `MEDICO_RURAL` debe tener `centroId` (`custom:centro` en modo `jwt` o `X-Centro` en modo `cabeceras`), y el recurso debe ser de su centro. Si no se sabe de qué centro es el recurso (un paciente nuevo), se permite.
- **AC-02** El `ESPECIALISTA` solo actúa si es el especialista del cupo (cierre, receta) o atiende al paciente en algún cupo (historial). Si no se puede demostrar la relación, se deniega.
- **AC-03** El `GESTOR_RED` debe tener `redId` (`custom:red` en modo `jwt` o `X-Red` en modo `cabeceras`) y el recurso debe ser de esa red (`redsalud.red.id`).
- **AC-04** El `PACIENTE` solo accede a lo que es suyo (`sub`/`X-Actor` coincide con el paciente del recurso). Si no se sabe de quién es, se deniega.
- **AC-05** Al cerrar un episodio que ya existe manda su propio cupo: el `cupoId` del cuerpo se ignora, para que nadie cierre un episodio ajeno enviando el id de un cupo propio.

**Auditoría y respuestas `401` / `403` (AC-06)**

- **AC-06 (autenticación JWT fallida → `401`)**: en modo `jwt`, si falta el token Bearer o la firma/expiración/emisor/`kid` es inválido, el `AuthenticationEntryPoint` de `SeguridadJwtConfig` publica `AccesoClinico("anonimo", uri, "jwt-ausente-o-invalido", false)` y responde `401 Unauthorized` con cabecera `WWW-Authenticate: Bearer`, `Content-Type: application/json` y cuerpo `{"error":"token bearer requerido o invalido"}`.
- **AC-06 (autorización RBAC/ABAC o identidad → `403`)**: toda negación en `AccesoService` (`resolver` o `autorizar`) publica `AccesoClinico(actor, "acceso:<ACCION|identidad>", "denegado:<motivo>", false)` **antes** de lanzar `AccesoDenegado`, que `ErroresApi` traduce a `403 Forbidden` con cuerpo `{"error":"<regla>: <motivo>"}` (o el motivo de identidad).
- **AC-06 (denegación en capa Spring Security → `403`)**: si una regla de Spring Security deniega una petición ya autenticada, el `AccessDeniedHandler` de `SeguridadJwtConfig` publica `AccesoClinico(actor, uri, "acceso-denegado-jwt", false)` y responde `403 Forbidden` con cuerpo `{"error":"acceso denegado"}`.

## 5. Arquitectura

```
Petición → SeguridadJwtConfig (FILTRO HTTP · STATELESS, sin CSRF)
             ├─ modo=jwt: valida Authorization: Bearer <JWT> (JWKS / COGNITO_ISSUER_URI)
             │    ├─ cognitoJwtConverter(): custom:rol + cognito:groups → ROLE_<ROL>
             │    ├─ token ausente/inválido → AccesoClinico("anonimo", uri, "jwt-ausente-o-invalido", false) + 401 (WWW-Authenticate: Bearer)
             │    └─ denegación Spring Security → AccesoClinico(actor, uri, "acceso-denegado-jwt", false) + 403
             └─ modo=cabeceras: permitAll() (solo desarrollo local / pruebas)
           ↓
           EntradaApi / SincronizacionApi (PUNTO DE CUMPLIMIENTO)
             1. Identidad.de(acceso, cabeceras) → Actor
                  ├─ Si hay JwtAuthenticationToken: lee sub, custom:rol (o cognito:groups[0]), custom:centro, custom:red (IGNORA X-*)
                  └─ Si no hay JWT: lee X-Actor, X-Rol, X-Centro, X-Red
             2. reúne atributos                 → Agenda, Teleconsulta (PUNTOS DE INFORMACIÓN)
             3. acceso.autorizar(...)           → PoliticaDeAcceso (PUNTO DE DECISIÓN)
                  ├─ MatrizDePermisos           (RBAC)
                  └─ ReglasDeAtributo           (ABAC: AC-01 a AC-04)
                Denegada → AccesoClinico(false) + ErroresApi → 403
             4. delega en el módulo dueño
```

- `acceso.politica` es **Java puro** y funcional: `PoliticaDeAcceso.autorizar` es una función pura que
  devuelve `Autorizacion` (`sealed`: `Permitida` | `Denegada(motivo, regla)`).
- La API decide QUÉ atributos importan para cada endpoint; la política decide QUÉ HACER con ellos.
- `SeguridadJwtConfig` e `Identidad` viven en `redsalud-app` (`com.redsalud.andina.entrada`), por lo que `redsalud-acceso` y los demás módulos de negocio no dependen de Spring Security ni de ningún otro módulo (`FronterasTest` sigue pasando).

## 6. Principios y patrones

| Principio / patrón | Dónde |
| --- | --- |
| **OAuth2 Resource Server Stateless** | `SeguridadJwtConfig`: validación criptográfica RS256 sin estado y sin CSRF |
| **Separación por perfil (`jwt` vs `cabeceras`)** | `application-prod.yml` (`COGNITO_ISSUER_URI`) vs `application.yml` (local/H2) |
| **Anti-suplantación en origen de identidad** | `Identidad.de`: si existe `JwtAuthenticationToken`, las cabeceras `X-*` se ignoran |
| **Lista blanca / mínimo privilegio** | `MatrizDePermisos`: solo lo explícitamente permitido |
| **Separación decisión / cumplimiento** | `PoliticaDeAcceso` decide; `AccesoService` + la API hacen cumplir |
| **Resultado tipado** | `Autorizacion` es `sealed`; el motivo y la regla viajan hasta Auditoría |
| **OCP** | Un rol nuevo obliga a completar el `switch` de `ReglasDeAtributo` (no compila si falta) |
| **Funciones puras** | Matriz y reglas sin estado ni efectos; se prueban sin Spring |
| **Fail closed** | Si falta un atributo necesario (relación, paciente, centro del médico, red) o el JWT falla, se deniega |

## 7. Estado actual y simplificaciones

- **Identidad dual (`cabeceras` vs `jwt`)**: el modo `cabeceras` (`application.yml`) y la consola estática `index.html` se conservan únicamente para desarrollo local con H2 y pruebas de contrato de dominio (`AutorizacionTest`, `EsqueletoTest`). En producción (`redsalud.seguridad.modo=jwt` en `application-prod.yml`), la identidad proviene exclusivamente de un JWT OIDC firmado (Amazon Cognito vía `COGNITO_ISSUER_URI`).
- **Cumplimiento RBAC/ABAC en controladores**: aunque `SeguridadJwtConfig` activa `@EnableMethodSecurity`, la autorización de negocio sigue ejecutándose mediante `Identidad.de` + `AccesoService.autorizar` en `EntradaApi` y `SincronizacionApi` para conservar las reglas ABAC (`AC-01` a `AC-05`) y la auditoría uniforme en `AccesoClinico`.
- **Mensajes heredados y Actuator**: algunos mensajes de error de `AccesoService` y `ReglasDeAtributo` conservan el texto `(X-Actor)`, `(X-Rol)`, `(X-Centro)` o `(X-Red)` por compatibilidad con el núcleo agnóstico del transporte; además, `/actuator/health` ya está permitido en `SeguridadJwtConfig` a la espera de agregar `spring-boot-starter-actuator` en `redsalud-app/pom.xml` si se habilita monitoreo.
- **Red única y equipo tratante**: la red del despliegue es una propiedad (`redsalud.red.id`, por defecto `red-andina`), y la relación especialista–paciente se deduce de los cupos de Agenda (migración `V9`).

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
| Modo `jwt`: petición sin token → 401 con `WWW-Authenticate: Bearer` y auditoría | `JwtContratoRealTest.sinTokenResponde401ConWwwAuthenticateYAudita` |
| Modo `jwt`: firma RS256 inválida contra JWKS HTTP real → 401 | `JwtContratoRealTest.tokenConFirmaInvalidaResponde401` |
| Modo `jwt`: anti-suplantación (`PACIENTE` JWT + `X-Actor`/`X-Rol` falsificados) → 403 auditado | `JwtContratoRealTest.jwtPacienteConCabecerasFalsificadasEsRechazado403YAudita` |
| Modo `jwt`: claims `custom:rol`, `custom:centro`, `custom:red` válidos por JWKS HTTP real → 200 + `X-Data-Freshness` | `JwtContratoRealTest.jwtEspecialistaValidoPorJwksHttpResponde200ConFreshness` |
| Fronteras entre los 9 módulos de negocio intactas | `FronterasTest` |
