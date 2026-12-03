package com.redsalud.andina.sincronizacion.dominio;

import static com.redsalud.andina.sincronizacion.dominio.Datos.cupo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConsistenciaFuerteTest {

    private final PoliticaDeConflicto politica = PoliticaDeConflicto.para(TipoRecurso.CUPO);
    private final EstadoClinico cupoEnVersion1 = EstadoClinico.nuevo("CUPO-7", TipoRecurso.CUPO)
            .conValor("estado", new ValorSellado("RESERVADO", Datos.T1, "centro-1"));

    @Test
    @DisplayName("RN-12 · Editado sobre la versión vigente: se aplica y la versión sube en 1")
    void versionVigenteSeAplica() {
        Decision decision = politica.decidir(cupoEnVersion1, cupo("CUPO-7", "LIBERADO", 1), "centro-2");

        Decision.Aplicado aplicado = assertInstanceOf(Decision.Aplicado.class, decision);
        assertEquals(2L, aplicado.versionResultante());
        assertEquals("LIBERADO", aplicado.estado().valorDe("estado").orElseThrow().valor());
    }

    @Test
    @DisplayName("RN-12 · Editado sobre una versión vieja: se rechaza y el recurso no cambia")
    void versionViejaSeRechaza() {
        Decision decision = politica.decidir(cupoEnVersion1, cupo("CUPO-7", "RESERVADO-OTRO", 0), "centro-2");

        Decision.Rechazado rechazo = assertInstanceOf(Decision.Rechazado.class, decision);
        assertEquals(MotivoRechazo.VERSION_DESACTUALIZADA, rechazo.motivo());
        assertEquals(1L, rechazo.versionActual());
        assertTrue(decision.estadoModificado().isEmpty());
    }

    @Test
    @DisplayName("RN-14 · El mismo valor sobre la versión vigente: sin cambios")
    void mismoValorSinCambios() {
        Decision decision = politica.decidir(cupoEnVersion1, cupo("CUPO-7", "RESERVADO", 1), "centro-2");

        assertInstanceOf(Decision.SinCambios.class, decision);
        assertEquals(1L, decision.versionResultante());
    }
}
