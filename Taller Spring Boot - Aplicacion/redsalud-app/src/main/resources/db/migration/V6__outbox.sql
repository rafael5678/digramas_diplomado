-- Flyway V6 · OUTBOX de Receta: el mensaje para farmacia se escribe en la misma transacción que la receta.
-- El despacho lo entrega a la cola y borra la fila.
CREATE TABLE receta.outbox (
  id VARCHAR(64) PRIMARY KEY,
  tipo VARCHAR(64) NOT NULL,
  cuerpo VARCHAR(2000) NOT NULL,
  estado VARCHAR(32) NOT NULL,
  creado_en TIMESTAMP NOT NULL
);
