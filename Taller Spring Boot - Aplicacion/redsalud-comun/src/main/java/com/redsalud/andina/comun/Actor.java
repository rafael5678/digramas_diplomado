package com.redsalud.andina.comun;

/**
 * Quién está haciendo la petición: id, rol (MEDICO_RURAL, ESPECIALISTA...), centro de salud y red.
 *
 * <p>Lo construye el módulo Acceso a partir de las cabeceras HTTP y viaja a los demás módulos.
 * Vive en "comun" porque todos lo necesitan y no debe pertenecer a ningún módulo en particular.
 * Los atributos {@code centroId} y {@code redId} alimentan las reglas ABAC (vacíos si no aplican).</p>
 */
public record Actor(String id, String rol, String centroId, String redId) {}
