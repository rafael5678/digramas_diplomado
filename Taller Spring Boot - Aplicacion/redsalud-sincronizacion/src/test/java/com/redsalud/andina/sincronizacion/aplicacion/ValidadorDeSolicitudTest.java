package com.redsalud.andina.sincronizacion.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SolicitudSincronizacion;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SolicitudSincronizacion.CambioSolicitado;
import com.redsalud.andina.sincronizacion.aplicacion.validacion.Validacion;
import com.redsalud.andina.sincronizacion.aplicacion.validacion.ValidadorDeSolicitud;
import com.redsalud.andina.sincronizacion.dominio.Datos;
import com.redsalud.andina.sincronizacion.dominio.LoteSincronizacion;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ValidadorDeSolicitudTest {

    private final ValidadorDeSolicitud validador = new ValidadorDeSolicitud();

    private static CambioSolicitado notaValida(String episodio) {
        return new CambioSolicitado(episodio, "NOTA_CLINICA", "notas", "Estable", 0L, Datos.T1);
    }

    private List<String> motivos(SolicitudSincronizacion solicitud) {
        return assertInstanceOf(Validacion.Invalida.class, validador.validar(solicitud)).motivos();
    }

    @Test
    @DisplayName("RN-02 · Sin cuerpo: el lote está vacío y se rechaza")
    void sinCuerpo() {
        List<String> motivos = motivos(new SolicitudSincronizacion("K1", "centro-1", "medico-1", null));

        assertEquals(List.of("el lote no trae cambios: no hay nada que sincronizar"), motivos);
    }

    @Test
    @DisplayName("RN-06 · Junta TODOS los motivos, no solo el primero")
    void juntaTodosLosMotivos() {
        CambioSolicitado malo = new CambioSolicitado("ep-1", "RADIOGRAFIA", "notas", "x", -1L, null);

        List<String> motivos = motivos(new SolicitudSincronizacion(" ", "", "medico-1", List.of(malo)));

        assertEquals(5, motivos.size());
        assertTrue(motivos.get(0).startsWith("Idempotency-Key"));
        assertTrue(motivos.get(1).startsWith("X-Centro"));
        assertTrue(motivos.get(2).startsWith("cambios[0]: tipoRecurso"));
        assertTrue(motivos.get(3).startsWith("cambios[0]: versionBase"));
        assertTrue(motivos.get(4).startsWith("cambios[0]: selladoEn"));
    }

    @Test
    @DisplayName("RN-04 · El mismo campo del mismo recurso dos veces en un lote se rechaza")
    void campoRepetido() {
        List<String> motivos = motivos(new SolicitudSincronizacion("K1", "centro-1", "medico-1",
                List.of(notaValida("ep-1"), notaValida("ep-1"))));

        assertEquals(List.of("el campo ep-1#notas viene repetido en el lote"), motivos);
    }

    @Test
    @DisplayName("Una solicitud válida se convierte en un lote del dominio")
    void solicitudValida() {
        Validacion<LoteSincronizacion> resultado = validador.validar(new SolicitudSincronizacion("K1", "centro-1",
                "medico-1", List.of(notaValida("ep-1"), notaValida("ep-2"))));

        LoteSincronizacion lote = resultado.plegar(valido -> valido, motivos -> {
            throw new AssertionError("se esperaba válida: " + motivos);
        });
        assertEquals(2, lote.cambios().size());
        assertEquals("centro-1", lote.centroId());
    }
}
