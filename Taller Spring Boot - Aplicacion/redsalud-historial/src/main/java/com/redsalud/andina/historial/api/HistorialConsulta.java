package com.redsalud.andina.historial.api;

/**
 * Respuesta del historial en NUESTRO modelo.
 *
 * @param resumen  resumen clínico del paciente
 * @param frescura qué tan reciente es: FRESCO (copia vigente), LEGADO (recién traído) o VENCIDO
 *                 (el legado no respondió y se devuelve la última copia). Viaja en la cabecera X-Data-Freshness.
 */
public record HistorialConsulta(String resumen, String frescura) {
}
