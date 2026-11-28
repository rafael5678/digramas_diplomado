package com.redsalud.andina.sincronizacion.dominio;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * NÚCLEO FUNCIONAL · Decide qué pasa con cada cambio de un lote. No lee ni escribe la base de datos: recibe
 * una función para consultar el estado vigente y devuelve un {@link Procesamiento} con todo lo que hay que
 * guardar. Por eso se prueba sin Spring, sin base de datos y sin dobles complicados.
 *
 * <p>El tiempo y los ids se inyectan ({@link Clock}, {@link Supplier}) para que el resultado sea predecible.</p>
 */
public final class ProcesadorDeLote {

    private final FabricaDeEventos eventos;
    private final Clock reloj;

    public ProcesadorDeLote(Supplier<String> ids, Clock reloj) {
        this.eventos = new FabricaDeEventos(ids);
        this.reloj = reloj;
    }

    /**
     * Procesa los cambios en el orden en que llegaron. Si dos cambios del lote tocan el mismo recurso, el
     * segundo ve el estado que dejó el primero (por eso se lleva el estado "en curso" de cada recurso).
     */
    public Procesamiento procesar(LoteSincronizacion lote, Function<String, Optional<EstadoClinico>> estadoVigente) {
        Instant ahora = Instant.now(reloj);
        Map<String, EstadoClinico> enCurso = new LinkedHashMap<>();
        Map<String, EstadoClinico> modificados = new LinkedHashMap<>();
        List<ResultadoCambio> resultados = new ArrayList<>();
        List<EventoClinico> producidos = new ArrayList<>();

        for (CambioClinico cambio : lote.cambios()) {
            EstadoClinico actual = enCurso.computeIfAbsent(cambio.agregadoId(),
                    id -> estadoVigente.apply(id).orElseGet(() -> EstadoClinico.nuevo(id, cambio.tipo())));
            Decision decision = decidir(actual, cambio, lote.centroId());

            resultados.add(ResultadoCambio.de(cambio, decision));
            producidos.addAll(eventos.eventosDe(decision, cambio, lote, ahora));
            decision.estadoModificado().ifPresent(nuevo -> {
                enCurso.put(nuevo.agregadoId(), nuevo);
                modificados.put(nuevo.agregadoId(), nuevo);
            });
        }
        return new Procesamiento(resultados, List.copyOf(modificados.values()), producidos);
    }

    /** El tipo de un recurso no cambia; superado ese control, decide la política de su tipo. */
    static Decision decidir(EstadoClinico actual, CambioClinico cambio, String centroId) {
        if (actual.tipo() != cambio.tipo()) {
            return new Decision.Rechazado(MotivoRechazo.TIPO_INCOMPATIBLE, actual.version());
        }
        return PoliticaDeConflicto.para(cambio.tipo()).decidir(actual, cambio, centroId);
    }

    /**
     * Todo lo que el procesamiento de un lote produjo.
     *
     * @param resultados         uno por cambio, en el mismo orden del lote
     * @param estadosModificados solo los recursos que cambiaron (versión final de cada uno)
     * @param eventos            eventos a guardar en la bandeja de salida (puede ser vacía, nunca con eventos vacíos)
     */
    public record Procesamiento(List<ResultadoCambio> resultados, List<EstadoClinico> estadosModificados,
                                List<EventoClinico> eventos) {
        public Procesamiento {
            resultados = List.copyOf(resultados);
            estadosModificados = List.copyOf(estadosModificados);
            eventos = List.copyOf(eventos);
        }
    }
}
