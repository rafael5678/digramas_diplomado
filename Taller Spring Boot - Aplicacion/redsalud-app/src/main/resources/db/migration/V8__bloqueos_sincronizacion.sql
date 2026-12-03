CREATE TABLE sincronizacion.bloqueo (id INT PRIMARY KEY);
INSERT INTO sincronizacion.bloqueo (id) SELECT * FROM SYSTEM_RANGE(0, 63);
