# Despliegue en AWS · RedSalud Andina

| | |
| --- | --- |
| Cuenta / región | `215152115229` · `us-east-1` (Norte de Virginia) |
| Entrada pública | `http://redsalud-alb-806049097.us-east-1.elb.amazonaws.com` |
| Monitor (serverless) | `https://orms26vrcj.execute-api.us-east-1.amazonaws.com/estado` |
| Estado | Desplegado. Falta probar `/api/*` con un token de Cognito. |

## 1. Arquitectura

```mermaid
flowchart LR
  U[Cliente / navegador] -->|HTTP 80| ALB[ALB redsalud-alb]
  ALB -->|8080| ECS[ECS Fargate<br/>servicio-redsalud<br/>1 a 3 tareas]
  ECS -->|5432| RDS[(RDS PostgreSQL 18<br/>db-redsalud-grupoa)]
  ECS -->|verifica JWT RS256| COG[Cognito<br/>us-east-1_8oL1Pw5Og]
  ECS --> CW[CloudWatch Logs]
  SM[Secrets Manager] -. clave de la base .-> ECS
  ECR[ECR redsalud-backend] -. imagen .-> ECS
  M[Cliente / docente] -->|GET /estado| APIGW[API Gateway HTTP]
  APIGW --> L[Lambda redsalud-monitor]
  L -->|busca la tarea| ECSAPI[API de ECS]
  L -->|GET /auth/jwks.json| ALB
```

Toda la aplicación (los 11 módulos) corre en **un solo contenedor**: es un monolito modular. La Lambda es una
función **auxiliar** de monitoreo; no duplica ningún endpoint de la API.

## 2. Recursos

| Pieza | Recurso | Detalle |
| --- | --- | --- |
| Imagen | ECR `redsalud-backend` | `Dockerfile` multi-stage (Maven + JRE 21). Tag en uso: `db-20261212` |
| Cómputo | ECS `cluster-redsalud` / servicio `servicio-redsalud` | Fargate, 1 vCPU, 3 GB, puerto 8080 |
| Tarea | `redsalud-backend-task:3` | Perfil `prod`, Cognito y base de datos (ver §3) |
| Autoescalado | Application Auto Scaling | Mínimo 1, máximo 3 tareas; política `redsalud-cpu-60` (CPU promedio 60 %) |
| Balanceador | ALB `redsalud-alb` + grupo de destino `redsalud-tg` | Listener HTTP 80 → 8080; health check `/auth/jwks.json` cada 15 s |
| Red | VPC por defecto `vpc-08f0a336e32c72db2` | `redsalud-alb-sg`: 80 desde internet. `redsalud-grupo`: 8080 **solo** desde el ALB |
| Base de datos | RDS `db-redsalud-grupoa` | PostgreSQL 18.3, `db.t3.micro`, privada; 5432 solo desde `redsalud-grupo` |
| Secreto | Secrets Manager (`rds!db-…`) | Clave de la base, administrada por RDS. Nadie la escribe a mano |
| Identidad | Cognito `us-east-1_8oL1Pw5Og` | Grupos `MEDICO_RURAL`, `ESPECIALISTA`, `GESTOR_RED`, `AUDITOR`, `PACIENTE`; atributos `custom:centro`, `custom:red` |
| Logs | CloudWatch `/ecs/redsalud-backend-task` | Salida del contenedor |
| Serverless | Lambda `redsalud-monitor` + API Gateway `redsalud-monitor-api` | `GET /estado`; límite de 20 peticiones/s (ráfaga 10) |
| Permisos | IAM `redsalud-monitor-rol` | La Lambda solo lee ECS y escribe logs |
| Permisos | IAM `ecsTaskExecutionRole` | Política `redsalud-leer-secreto-db`: solo lee el secreto de la base |

## 3. Configuración del contenedor

Variables de entorno de `redsalud-backend-task:3`. Spring Boot las lee directamente, así que no hay que tocar
`application.yml`.

| Variable | Valor |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod`: la identidad sale **solo** de un JWT de Cognito |
| `COGNITO_ISSUER_URI` | `https://cognito-idp.us-east-1.amazonaws.com/us-east-1_8oL1Pw5Og` |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://db-redsalud-grupoa.c0xwc8ecywqr.us-east-1.rds.amazonaws.com:5432/postgres` |
| `SPRING_DATASOURCE_USERNAME` | `postgres` |
| `SPRING_DATASOURCE_DRIVER_CLASS_NAME` | `org.postgresql.Driver` |
| `SPRING_DATASOURCE_PASSWORD` | Viene de Secrets Manager (campo `password`), no es texto plano |

Flyway crea las tablas al arrancar (migraciones `V1`–`V9`) y Hibernate solo **valida** que coincidan
(`ddl-auto: validate`). En local se sigue usando H2 en memoria; el driver de PostgreSQL y
`flyway-database-postgresql` están en `redsalud-app/pom.xml`.

## 4. Cómo probar

| Qué | Cómo | Resultado esperado |
| --- | --- | --- |
| La app responde | `curl http://redsalud-alb-806049097.us-east-1.elb.amazonaws.com/auth/jwks.json` | `200` con la llave pública |
| La seguridad está activa | `curl -i http://redsalud-alb-…/api/auditoria` (sin token) | `401` con `WWW-Authenticate: Bearer` |
| Monitor serverless | Abrir `https://orms26vrcj.execute-api.us-east-1.amazonaws.com/estado` | `{"estado":"ARRIBA", …}` |
| Conexión a la base | CloudWatch `/ecs/redsalud-backend-task` | `HikariPool-1 - Added connection org.postgresql…` y `Schema "public" is up to date` |
| Los datos persisten | `POST /api/sync` con token → reiniciar la tarea → reenviar el mismo lote | 1.ª vez `201`; después del reinicio `200` con `Idempotent-Replayed: true` |
| Autoescalado | ECS → servicio → *Escalamiento automático del servicio* | Mínimo 1, máximo 3; alarmas `TargetTracking-…-AlarmHigh/Low` |

El monitor responde:

```json
{"estado": "ARRIBA", "servicio": "servicio-redsalud", "url": "http://redsalud-alb-…", "ipTarea": "…",
 "codigoHttp": 200, "latenciaMs": 280, "revisadoEn": "2026-12-12T16:34:52Z"}
```

Posibles estados: `ARRIBA` (200), `DEGRADADO` (responde con otro código), `CAIDO` (no responde) y `SIN_TAREAS`.

## 5. Actualizar la aplicación

```bash
# En CloudShell, desde la carpeta del proyecto
REG=215152115229.dkr.ecr.us-east-1.amazonaws.com
aws ecr get-login-password | docker login -u AWS --password-stdin $REG
docker build -t $REG/redsalud-backend:<tag> .
docker push $REG/redsalud-backend:<tag>
# Crear una revisión nueva de redsalud-backend-task a partir de la ÚLTIMA (para no perder variables)
# cambiando solo la imagen, y desplegarla:
aws ecs update-service --cluster cluster-redsalud --service servicio-redsalud --task-definition redsalud-backend-task:<n>
```

Antes de desplegar, revisar qué revisión usa el servicio
(`aws ecs describe-services … --query 'services[0].taskDefinition'`): la cuenta es compartida y otro integrante
puede estar desplegando.

## 6. Pendientes

- **Cognito**: falta un cliente sin secreto (SPA) con `ALLOW_USER_PASSWORD_AUTH` para obtener tokens y probar
  `/api/*`. Hay que enviar el **ID token**, porque los `custom:*` solo vienen ahí.
- **Front**: con el perfil `prod`, los tokens de `/auth/login` (los locales) ya no se aceptan; para la demo el
  login debe hacerse con Cognito.
- **HTTPS**: el ALB solo escucha en HTTP 80. Para HTTPS hace falta un dominio y un certificado de ACM.

## 7. Costos y limpieza

ECS Fargate, el ALB (unos 16–20 USD al mes) y RDS consumen créditos aunque no se usen. Al terminar la entrega,
borrar en este orden: servicio ECS → ALB y grupo de destino → RDS → Lambda y API Gateway → imágenes de ECR.
