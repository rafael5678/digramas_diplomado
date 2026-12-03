package com.redsalud.andina.historial.adapter;

/**
 * Contrato para hablar con el sistema legado clínico (on-premise, SOAP, solo lectura, no se puede modificar).
 *
 * <p>Es una interfaz para poder cambiar la implementación sin tocar lo demás: hoy
 * {@link LegadoSoapSimulado}; mañana un cliente SOAP real. Las pruebas inyectan un legado lento o caído.</p>
 */
public interface LegadoCliente {
    /** Devuelve el texto crudo del legado, con su formato propio: "id|resumen". */
    String traerResumen(String pacienteId);
}
