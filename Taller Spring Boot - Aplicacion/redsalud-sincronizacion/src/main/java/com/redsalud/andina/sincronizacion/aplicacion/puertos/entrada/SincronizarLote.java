package com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada;

/** PUERTO DE ENTRADA · Caso de uso: aplicar el lote que envía un centro al reconectarse. */
@FunctionalInterface
public interface SincronizarLote {

    /** Nunca devuelve {@code null} ni un booleano: el resultado dice exactamente qué pasó. */
    ResultadoSincronizacion ejecutar(SolicitudSincronizacion solicitud);
}
