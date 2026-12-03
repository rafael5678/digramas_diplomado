package com.redsalud.andina.sincronizacion.dominio;

/**
 * PATRÓN STRATEGY · Cómo resolver un cambio que llega sobre un recurso que puede haber cambiado mientras
 * el centro estaba sin conexión.
 *
 * <p>Las implementaciones son funciones puras: misma entrada, misma decisión, sin tocar la base de datos.
 * Agregar un tipo de recurso no obliga a modificar las políticas existentes (principio abierto/cerrado).</p>
 */
public interface PoliticaDeConflicto {

    Decision decidir(EstadoClinico actual, CambioClinico cambio, String centroId);

    /** Tabla de resolución: lo crítico exige consistencia fuerte; lo asistencial se fusiona. */
    static PoliticaDeConflicto para(TipoRecurso tipo) {
        return tipo.esCritico() ? ConsistenciaFuerte.INSTANCIA : FusionPorCampo.INSTANCIA;
    }
}
