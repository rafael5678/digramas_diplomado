package com.redsalud.andina.comun;

/**
 * EVENTO compartido: "un cambio hecho sin conexión en un centro ya quedó aplicado en el servidor".
 *
 * <p>Lo publica Sincronización (desde su outbox) y lo escucha Teleconsulta. Es el LENGUAJE PUBLICADO entre
 * módulos: datos simples, sin clases internas de Sincronización, para que nadie dependa de su dominio.</p>
 *
 * <p>Puede llegar más de una vez (entrega "al menos una vez"): el consumidor descarta repetidos por
 * {@code eventoId}.</p>
 *
 * @param eventoId    id único del evento (clave de deduplicación)
 * @param agregadoId  recurso que cambió (episodio, cupo, receta)
 * @param tipoRecurso NOTA_CLINICA, SIGNOS_VITALES, CUPO o RECETA_FIRMADA
 * @param campo       campo que cambió
 * @param valor       valor vigente después del cambio
 * @param version     versión del recurso después del cambio
 * @param actorId     quién hizo el cambio en el centro
 * @param asistencial si es un dato de la atención (nota o signos) y no un recurso crítico
 */
public record CambioClinicoSincronizado(String eventoId, String agregadoId, String tipoRecurso, String campo,
                                        String valor, long version, String actorId, boolean asistencial) {
}
