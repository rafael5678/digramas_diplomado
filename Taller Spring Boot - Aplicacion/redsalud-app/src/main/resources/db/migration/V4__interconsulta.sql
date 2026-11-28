-- Flyway V4 · Módulo INTERCONSULTA. estado: SOLICITADA, AGENDADA, ATENDIDA o CERRADA (RF-07).
-- cupo_id es una referencia por id, sin llave foránea: el cupo pertenece a otro módulo.
CREATE SCHEMA IF NOT EXISTS interconsulta;
CREATE TABLE interconsulta.interconsulta (
  id VARCHAR(64) PRIMARY KEY,
  estado VARCHAR(40) NOT NULL,
  cupo_id VARCHAR(64),
  version BIGINT NOT NULL
);
