package com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada;

/** PUERTO DE ENTRADA · Caso de uso: vaciar la bandeja de salida (outbox) hacia los consumidores. */
@FunctionalInterface
public interface PublicarEventosPendientes {

    ReportePublicacion ejecutar(int maximo);
}
