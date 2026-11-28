package com.redsalud.andina.sincronizacion.dominio;

import static com.redsalud.andina.sincronizacion.dominio.Datos.T1;
import static com.redsalud.andina.sincronizacion.dominio.Datos.lote;
import static com.redsalud.andina.sincronizacion.dominio.Datos.nota;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HuellaTest {

    @Test
    @DisplayName("RN-07 · El mismo contenido da la misma huella, aunque cambie la llave")
    void mismoContenidoMismaHuella() {
        assertEquals(lote("K1", "centro-1", nota("ep-1", "Estable", T1)).huella(),
                lote("K2", "centro-1", nota("ep-1", "Estable", T1)).huella());
    }

    @Test
    @DisplayName("RN-07 · Otro valor da otra huella")
    void otroContenidoOtraHuella() {
        assertFalse(lote("K1", "centro-1", nota("ep-1", "Estable", T1)).huella()
                .equals(lote("K1", "centro-1", nota("ep-1", "Grave", T1)).huella()));
    }

    @Test
    @DisplayName("RN-02 · Un lote vacío no puede existir en el dominio")
    void loteVacioNoExiste() {
        assertThrows(IllegalArgumentException.class,
                () -> new LoteSincronizacion(new LlaveIdempotencia("K1"), "centro-1", "medico-1", List.of()));
    }
}
