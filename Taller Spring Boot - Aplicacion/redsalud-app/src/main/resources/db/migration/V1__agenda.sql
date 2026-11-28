-- Flyway V1 · Módulo AGENDA. Cada módulo tiene su ESQUEMA: los datos de un módulo no se mezclan con los de otro.
-- version: columna del bloqueo optimista (@Version), protege la consistencia fuerte del cupo.
CREATE SCHEMA IF NOT EXISTS agenda;
CREATE TABLE agenda.cupo (
  id VARCHAR(64) PRIMARY KEY,
  especialista VARCHAR(120) NOT NULL,
  reservado BOOLEAN NOT NULL,
  version BIGINT NOT NULL
);
