-- Flyway V8 · Sincronización por capas (ver docs/SPEC-sincronizacion.md, sección 9).
-- No se edita V7: Flyway guarda un checksum de cada migración aplicada. Los cambios van en una nueva.

-- La llave sin huella y el outbox de Teleconsulta quedan reemplazados.
DROP TABLE sincronizacion.llave;
DROP TABLE teleconsulta.outbox;

-- Llave de idempotencia + huella del contenido (RN-07 a RN-09).
CREATE TABLE sincronizacion.llave_idempotencia (
  clave        VARCHAR(128) PRIMARY KEY,
  huella       VARCHAR(64)  NOT NULL,
  procesada_en TIMESTAMP    NOT NULL
);

-- La respuesta exacta de cada cambio, para devolver lo mismo en un reintento.
CREATE TABLE sincronizacion.llave_resultado (
  clave              VARCHAR(128) NOT NULL REFERENCES sincronizacion.llave_idempotencia (clave),
  orden              INT          NOT NULL,
  agregado_id        VARCHAR(64)  NOT NULL,
  campo              VARCHAR(64)  NOT NULL,
  estado             VARCHAR(32)  NOT NULL,
  version_base       BIGINT       NOT NULL,
  version_resultante BIGINT       NOT NULL,
  PRIMARY KEY (clave, orden)
);

-- Estado vigente de cada recurso: versión de negocio + bloqueo optimista de JPA.
CREATE TABLE sincronizacion.estado_clinico (
  agregado_id  VARCHAR(64) PRIMARY KEY,
  tipo_recurso VARCHAR(32) NOT NULL,
  version      BIGINT      NOT NULL,
  bloqueo      BIGINT      NOT NULL
);

-- Valor vigente de cada campo con su sello (last-writer-wins por campo).
CREATE TABLE sincronizacion.estado_campo (
  agregado_id VARCHAR(64)   NOT NULL REFERENCES sincronizacion.estado_clinico (agregado_id),
  nombre      VARCHAR(64)   NOT NULL,
  valor       VARCHAR(2000) NOT NULL,
  sellado_en  TIMESTAMP     NOT NULL,
  centro_id   VARCHAR(64)   NOT NULL,
  PRIMARY KEY (agregado_id, nombre)
);

-- Outbox: el evento se escribe en la misma transacción que el cambio y la tarea programada lo publica.
CREATE TABLE sincronizacion.evento_saliente (
  id           VARCHAR(36)   PRIMARY KEY,
  agregado_id  VARCHAR(64)   NOT NULL,
  tipo         VARCHAR(64)   NOT NULL,
  payload      VARCHAR(4000) NOT NULL,
  estado       VARCHAR(16)   NOT NULL CHECK (estado IN ('PENDIENTE', 'PUBLICADO')),
  intentos     INT           NOT NULL,
  ultimo_error VARCHAR(500),
  creado_en    TIMESTAMP     NOT NULL,
  orden        INT           NOT NULL,
  publicado_en TIMESTAMP
);
CREATE INDEX evento_saliente_pendientes ON sincronizacion.evento_saliente (estado, creado_en, orden);

-- Deduplicación PERSISTENTE del consumidor de Teleconsulta (antes era un Set en memoria).
CREATE TABLE teleconsulta.evento_procesado (
  evento_id    VARCHAR(36) PRIMARY KEY,
  procesado_en TIMESTAMP   NOT NULL
);
