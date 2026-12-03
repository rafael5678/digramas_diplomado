package com.redsalud.andina.historial.api;

/**
 * PUERTO público del módulo Historial: lo único que los demás deberían usar.
 *
 * <p>Quien consulta recibe nuestro modelo ({@link HistorialConsulta}), nunca el texto del legado. El paquete
 * {@code api} es la "puerta" del módulo; {@code adapter}, {@code application} y {@code persistence} son internos.</p>
 */
public interface HistorialClinicoPort {
    HistorialConsulta consultar(String pacienteId);
}
