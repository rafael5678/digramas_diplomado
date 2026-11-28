package com.redsalud.andina.sincronizacion.dominio;

import static com.redsalud.andina.sincronizacion.dominio.Datos.T1;
import static com.redsalud.andina.sincronizacion.dominio.Datos.T2;
import static com.redsalud.andina.sincronizacion.dominio.Datos.nota;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FusionPorCampoTest {

    private final PoliticaDeConflicto politica = PoliticaDeConflicto.para(TipoRecurso.NOTA_CLINICA);
    private final EstadoClinico vacio = EstadoClinico.nuevo("ep-1", TipoRecurso.NOTA_CLINICA);

    private EstadoClinico conNota(String valor, java.time.Instant sello, String centro) {
        return vacio.conValor("notas", new ValorSellado(valor, sello, centro));
    }

    @Test
    @DisplayName("Campo nuevo: se aplica sin conflicto")
    void campoNuevo() {
        Decision decision = politica.decidir(vacio, nota("ep-1", "Paciente estable", T1), "centro-1");

        assertInstanceOf(Decision.Aplicado.class, decision);
        assertEquals(1L, decision.versionResultante());
    }

    @Test
    @DisplayName("RN-13 · Gana la edición más reciente y se conservan los dos valores")
    void ganaLaMasReciente() {
        Decision decision = politica.decidir(conNota("Dolor abdominal", T1, "centro-1"),
                nota("ep-1", "Apendicitis", T2), "hospital");

        Decision.Fusionado fusion = assertInstanceOf(Decision.Fusionado.class, decision);
        assertTrue(fusion.ganoElEntrante());
        assertEquals("Apendicitis", fusion.ganador().valor());
        assertEquals("Dolor abdominal", fusion.vigente().valor());
        assertEquals(2L, fusion.versionResultante());
    }

    @Test
    @DisplayName("RN-13 · Una edición vieja que llega tarde no pisa la nueva, pero queda registrada")
    void edicionViejaQueLlegaTarde() {
        Decision decision = politica.decidir(conNota("Apendicitis", T2, "hospital"),
                nota("ep-1", "Dolor abdominal", T1), "centro-1");

        Decision.Fusionado fusion = assertInstanceOf(Decision.Fusionado.class, decision);
        assertFalse(fusion.ganoElEntrante());
        assertEquals("Apendicitis", fusion.ganador().valor());
        assertEquals("Dolor abdominal", fusion.entrante().valor());
        assertTrue(decision.estadoModificado().isEmpty());
    }

    @Test
    @DisplayName("RN-13 · Empate de sello: decide el centro, así el resultado es siempre el mismo")
    void empateDecideElCentro() {
        Decision decision = politica.decidir(conNota("A", T1, "centro-1"), nota("ep-1", "B", T1), "centro-2");

        assertTrue(assertInstanceOf(Decision.Fusionado.class, decision).ganoElEntrante());
    }

    @Test
    @DisplayName("RN-14 · El mismo valor: sin cambios")
    void mismoValor() {
        Decision decision = politica.decidir(conNota("Estable", T1, "centro-1"), nota("ep-1", "Estable", T2), "centro-2");

        assertInstanceOf(Decision.SinCambios.class, decision);
    }
}
