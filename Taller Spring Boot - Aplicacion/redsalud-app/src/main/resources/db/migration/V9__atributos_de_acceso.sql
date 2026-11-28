-- Flyway V9 · Atributos para el control de acceso ABAC (docs/SPEC-acceso.md) y exámenes (RF-04).

-- El cupo recuerda para quién y desde qué centro se reservó: con eso se sabe qué especialista atiende a qué
-- paciente (AC-02), qué paciente es dueño de qué teleconsulta (AC-04) y de qué centro es el recurso (AC-01).
ALTER TABLE agenda.cupo ADD COLUMN paciente_id VARCHAR(64);
ALTER TABLE agenda.cupo ADD COLUMN centro_id VARCHAR(64);

-- RF-04 · Exámenes adjuntados a un episodio.
CREATE TABLE teleconsulta.examen (
  id            VARCHAR(36)  PRIMARY KEY,
  episodio_id   VARCHAR(64)  NOT NULL REFERENCES teleconsulta.episodio (id),
  nombre        VARCHAR(200) NOT NULL,
  adjuntado_por VARCHAR(64)  NOT NULL,
  adjuntado_en  TIMESTAMP    NOT NULL
);
