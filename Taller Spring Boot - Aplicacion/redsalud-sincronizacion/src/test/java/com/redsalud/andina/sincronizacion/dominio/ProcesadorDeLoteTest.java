package com.redsalud.andina.sincronizacion.dominio;

import static com.redsalud.andina.sincronizacion.dominio.Datos.T1;
import static com.redsalud.andina.sincronizacion.dominio.Datos.T2;
import static com.redsalud.andina.sincronizacion.dominio.Datos.cupo;
import static com.redsalud.andina.sincronizacion.dominio.Datos.lote;
import static com.redsalud.andina.sincronizacion.dominio.Datos.nota;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.redsalud.andina.sincronizacion.dominio.ProcesadorDeLote.Procesamiento;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProcesadorDeLoteTest {

    private final ProcesadorDeLote procesador = new ProcesadorDeLote(Datos.ids(), Datos.RELOJ);

    private static Function<String, Optional<EstadoClinico>> servidor(EstadoClinico... estados) {
        Map<String, EstadoClinico> porId = new java.util.HashMap<>();
        for (EstadoClinico estado : estados) {
            porId.put(estado.agregadoId(), estado);
        }
        return id -> Optional.ofNullable(porId.get(id));
    }

    @Test
    @DisplayName("Un cambio nuevo: APLICADO, un estado a guardar y un evento CambioAplicado")
    void cambioNuevo() {
        Procesamiento p = procesador.procesar(lote("K1", "centro-1", nota("ep-1", "Estable", T1)), servidor());

        assertEquals(EstadoCambio.APLICADO, p.resultados().get(0).estado());
        assertEquals(1, p.estadosModificados().size());
        assertInstanceOf(EventoClinico.CambioAplicado.class, p.eventos().get(0));
    }

    @Test
    @DisplayName("RN-14 · SIN_CAMBIOS no guarda estado ni produce eventos (no hay eventos vacíos)")
    void sinCambiosNoProduceEventos() {
        EstadoClinico vigente = EstadoClinico.nuevo("ep-1", TipoRecurso.NOTA_CLINICA)
                .conValor("notas", new ValorSellado("Estable", T1, "centro-1"));

        Procesamiento p = procesador.procesar(lote("K1", "centro-2", nota("ep-1", "Estable", T2)), servidor(vigente));

        assertEquals(EstadoCambio.SIN_CAMBIOS, p.resultados().get(0).estado());
        assertTrue(p.estadosModificados().isEmpty());
        assertTrue(p.eventos().isEmpty());
    }

    @Test
    @DisplayName("Dos cambios del mismo recurso en un lote: el segundo ve lo que dejó el primero")
    void dosCambiosDelMismoRecurso() {
        CambioClinico notas = nota("ep-1", "Estable", T1);
        CambioClinico presion = new CambioClinico("ep-1", TipoRecurso.NOTA_CLINICA, "presion", "120/80", 0, T1);

        Procesamiento p = procesador.procesar(lote("K1", "centro-1", notas, presion), servidor());

        assertEquals(List.of(1L, 2L), p.resultados().stream().map(ResultadoCambio::versionResultante).toList());
        assertEquals(1, p.estadosModificados().size());
        assertEquals(2L, p.estadosModificados().get(0).version());
    }

    @Test
    @DisplayName("Fusión en la que gana el centro: CambioAplicado + ConflictoResuelto con los dos valores")
    void fusionProduceDosEventos() {
        EstadoClinico vigente = EstadoClinico.nuevo("ep-1", TipoRecurso.NOTA_CLINICA)
                .conValor("notas", new ValorSellado("Dolor abdominal", T1, "centro-1"));

        Procesamiento p = procesador.procesar(lote("K2", "hospital", nota("ep-1", "Apendicitis", T2)), servidor(vigente));

        assertEquals(2, p.eventos().size());
        EventoClinico.ConflictoResuelto conflicto = assertInstanceOf(EventoClinico.ConflictoResuelto.class, p.eventos().get(1));
        assertEquals("Dolor abdominal", conflicto.valorVigente());
        assertEquals("Apendicitis", conflicto.valorEntrante());
    }

    @Test
    @DisplayName("RN-16 · Un recurso no cambia de tipo: TIPO_INCOMPATIBLE y evento de rechazo")
    void tipoIncompatible() {
        EstadoClinico unCupo = EstadoClinico.nuevo("X-1", TipoRecurso.CUPO);

        Procesamiento p = procesador.procesar(lote("K3", "centro-1", nota("X-1", "texto", T1)), servidor(unCupo));

        assertEquals(EstadoCambio.TIPO_INCOMPATIBLE, p.resultados().get(0).estado());
        assertInstanceOf(EventoClinico.CambioRechazado.class, p.eventos().get(0));
        assertTrue(p.estadosModificados().isEmpty());
    }

    @Test
    @DisplayName("RN-12 · Cupo desactualizado: CONFLICTO_DE_VERSION con la versión vigente")
    void cupoDesactualizado() {
        EstadoClinico cupoV1 = EstadoClinico.nuevo("CUPO-7", TipoRecurso.CUPO)
                .conValor("estado", new ValorSellado("RESERVADO", T1, "centro-1"));

        Procesamiento p = procesador.procesar(lote("K4", "centro-2", cupo("CUPO-7", "RESERVADO", 0)), servidor(cupoV1));

        ResultadoCambio resultado = p.resultados().get(0);
        assertEquals(EstadoCambio.CONFLICTO_DE_VERSION, resultado.estado());
        assertEquals(0L, resultado.versionBase());
        assertEquals(1L, resultado.versionResultante());
    }
}
