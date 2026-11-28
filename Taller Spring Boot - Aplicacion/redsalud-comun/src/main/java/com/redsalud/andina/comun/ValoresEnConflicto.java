package com.redsalud.andina.comun;

/**
 * EVENTO: llegaron dos versiones distintas del mismo dato (conflicto de sincronización offline).
 *
 * <p>Regla de la Sesión 3: el conflicto se resuelve, pero NO se borra. Por eso se guardan los DOS
 * valores (el que ya estaba y el que llegó) y Auditoría los registra. Si solo se guardara el ganador,
 * el conflicto sería indetectable después.</p>
 *
 * @param agregado id del dato en conflicto (por ejemplo, el episodio)
 * @param guardado valor que ya tenía el servidor
 * @param llegado  valor distinto que trajo el centro al sincronizar
 */
public record ValoresEnConflicto(String agregado, String guardado, String llegado) {
}
