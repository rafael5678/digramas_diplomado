# RedSalud Andina — esqueleto Spring Boot

Un solo proceso. Nueve módulos de negocio y una API que es la única entrada. El centro no llama a un módulo directo.

| Módulo | Qué guarda |
| --- | --- |
| Acceso | Quién entra y qué puede hacer: roles (RBAC) y atributos de centro, red, paciente y relación clínica (ABAC) |
| Agenda | El cupo de los 9 especialistas |
| Interconsulta | El estado solicitada, agendada, atendida o cerrada |
| Teleconsulta | La visita y su cierre |
| Receta | La receta firmada |
| Sincronización | Los lotes del centro sin conexión: llave + huella, conflictos por tipo de recurso y su outbox |
| Historial | La copia del legado y su fecha de vigencia |
| Auditoría | Quién vio un documento |
| Reportes | Las cifras, a partir de eventos |

Historial es la frontera con el legado: puerto `HistorialClinicoPort`, traducción al modelo nuestro y degradación. La llamada al SOAP espera como máximo 2 segundos y, tras tres fallos, el circuito deja de llamarlo. Si el SOAP no responde, la API sigue contestando con la última copia y la cabecera `X-Data-Freshness`.

La receta firmada no sale directo a farmacia. Se escribe en `receta.outbox` en la misma transacción y un despacho la entrega a la cola. Cuando la cola la recibe, la fila se borra: el outbox solo transporta.

`POST /api/sync` recibe el lote de cambios que un centro hizo sin conexión. La llave y la huella del contenido quedan en la base, no en memoria: el mismo lote responde 201 la primera vez y 200 con el mismo cuerpo después; la misma llave con otro contenido responde 422; un lote vacío, 400 sin guardar nada. Cada cambio dice qué le pasó (`APLICADO`, `FUSIONADO`, `SIN_CAMBIOS`, `CONFLICTO_DE_VERSION`). Notas y signos se fusionan por campo y Auditoría guarda los dos valores; cupos y recetas firmadas exigen la versión vigente. Los eventos salen por `sincronizacion.evento_saliente` con una tarea programada cada 5 segundos, y Teleconsulta los consume una sola vez.

El módulo está en capas (dominio en Java puro, casos de uso con puertos, infraestructura con Spring y JPA). El contrato, las reglas y los principios están en [`docs/SPEC-sincronizacion.md`](docs/SPEC-sincronizacion.md).

Cada endpoint identifica al actor, reúne los atributos del recurso y pregunta a Acceso si puede actuar. Si no puede, responde 403 y el intento queda en Auditoría. La tabla de roles y las reglas AC-00 a AC-06 están en [`docs/SPEC-acceso.md`](docs/SPEC-acceso.md).

## Cómo correrlo

Hace falta Java 21.

```
mvn test
mvn -pl redsalud-app spring-boot:run
```

La base de este esqueleto es H2 en memoria, con un esquema por módulo. En el despliegue real esos esquemas van en Aurora, en una sola región.

## Entradas

Cabeceras de identidad: `X-Actor`, `X-Rol` (`MEDICO_RURAL`, `ESPECIALISTA`, `GESTOR_RED`, `AUDITOR`, `PACIENTE`), `X-Centro` y `X-Red`.

- `POST /api/agenda/cupos/{id}/reservas` (médico rural)
- `POST /api/teleconsulta/episodios/{id}/cierre` (especialista del cupo)
- `GET /api/teleconsulta/episodios/{id}` (paciente de esa teleconsulta)
- `POST /api/teleconsulta/episodios/{id}/examenes` (médico rural del centro)
- `POST /api/recetas` (especialista del cupo)
- `POST /api/sync` (médico rural)
- `GET /api/historial/{pacienteId}` (médico rural o especialista que lo atiende)
- `GET /api/interconsultas/{cupoId}` (gestor de la red)
- `GET /api/auditoria` (auditor)
- `GET /api/reportes` (gestor de la red)
