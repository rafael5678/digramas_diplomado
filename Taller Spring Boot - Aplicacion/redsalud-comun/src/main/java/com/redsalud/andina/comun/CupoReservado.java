package com.redsalud.andina.comun;

/**
 * EVENTO de dominio: Agenda reservó un cupo con un especialista.
 *
 * <p>Tiene dos oyentes: Interconsulta (pasa la interconsulta a AGENDADA) y Reportes (suma uno a
 * la cifra de cupos reservados, RF-10). Agenda no conoce a ninguno de los dos.</p>
 */
public record CupoReservado(String cupoId, String pacienteId, String centroId) {}
