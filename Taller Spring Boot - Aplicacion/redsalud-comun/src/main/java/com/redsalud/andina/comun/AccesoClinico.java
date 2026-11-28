package com.redsalud.andina.comun;

/**
 * EVENTO compartido: "alguien tocó un dato clínico".
 *
 * <p>Lo publican Agenda, Teleconsulta, Receta e Historial cada vez que un actor lee o cambia algo
 * sensible, y lo escucha Auditoría (RF-08: quién, qué recurso, por qué, si se permitió). Así ningún
 * módulo llama directamente a Auditoría: solo avisa que pasó algo (acoplamiento por eventos).</p>
 *
 * <p>Es un {@code record} de Java: clase inmutable con constructor, getters, equals y toString
 * generados. Los eventos deben ser inmutables porque describen un hecho que ya ocurrió.</p>
 *
 * @param actorId   quién hizo la acción (cabecera X-Actor)
 * @param recurso   qué se tocó, con prefijo del módulo: "cupo:...", "receta:...", "historial:..."
 * @param motivo    para qué: reserva, firma, lectura, cierre, entrega
 * @param permitido si la acción se autorizó
 */
public record AccesoClinico(String actorId, String recurso, String motivo, boolean permitido) {}
