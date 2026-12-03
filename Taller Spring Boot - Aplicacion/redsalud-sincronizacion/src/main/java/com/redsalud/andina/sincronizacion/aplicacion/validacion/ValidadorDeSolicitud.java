package com.redsalud.andina.sincronizacion.aplicacion.validacion;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SolicitudSincronizacion;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SolicitudSincronizacion.CambioSolicitado;
import com.redsalud.andina.sincronizacion.dominio.CambioClinico;
import com.redsalud.andina.sincronizacion.dominio.LlaveIdempotencia;
import com.redsalud.andina.sincronizacion.dominio.LoteSincronizacion;
import com.redsalud.andina.sincronizacion.dominio.TipoRecurso;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Reglas RN-01 a RN-05 de la SPEC. Revisa la solicitud completa ANTES de tocar la base de datos y junta todos
 * los motivos. Si es válida, construye el lote del dominio; si no, nada se guarda (ni llave ni eventos).
 */
public final class ValidadorDeSolicitud {

    static final int LARGO_ID = 64;
    static final int LARGO_VALOR = 2000;

    public Validacion<LoteSincronizacion> validar(SolicitudSincronizacion solicitud) {
        List<String> motivos = Stream.of(
                        llave(solicitud.llave()),
                        texto("X-Centro", solicitud.centroId(), LARGO_ID),
                        texto("X-Actor", solicitud.actorId(), LARGO_ID),
                        cantidad(solicitud.cambios()),
                        cadaCambio(solicitud.cambios()),
                        camposRepetidos(solicitud.cambios()))
                .flatMap(List::stream)
                .toList();
        return motivos.isEmpty()
                ? new Validacion.Valida<>(construir(solicitud))
                : new Validacion.Invalida<>(motivos);
    }

    private static List<String> llave(String llave) {
        return LlaveIdempotencia.esValida(llave)
                ? List.of()
                : List.of("Idempotency-Key es obligatoria (1 a 128 caracteres: letras, dígitos, . _ : -)");
    }

    private static List<String> texto(String nombre, String valor, int maximo) {
        if (valor == null || valor.isBlank()) {
            return List.of(nombre + " es obligatorio");
        }
        return valor.length() > maximo ? List.of(nombre + " supera " + maximo + " caracteres") : List.of();
    }

    /** RN-02: un lote vacío no se sincroniza (no hay eventos vacíos). */
    private static List<String> cantidad(List<CambioSolicitado> cambios) {
        if (cambios.isEmpty()) {
            return List.of("el lote no trae cambios: no hay nada que sincronizar");
        }
        return cambios.size() > LoteSincronizacion.MAXIMO_CAMBIOS
                ? List.of("el lote supera " + LoteSincronizacion.MAXIMO_CAMBIOS + " cambios")
                : List.of();
    }

    private static List<String> cadaCambio(List<CambioSolicitado> cambios) {
        return IntStream.range(0, cambios.size())
                .boxed()
                .flatMap(i -> problemasDe(cambios.get(i)).stream().map(problema -> "cambios[" + i + "]: " + problema))
                .toList();
    }

    private static List<String> problemasDe(CambioSolicitado cambio) {
        if (cambio == null) {
            return List.of("viene vacío");
        }
        List<String> problemas = new ArrayList<>();
        problemas.addAll(texto("agregadoId", cambio.agregadoId(), LARGO_ID));
        problemas.addAll(texto("campo", cambio.campo(), LARGO_ID));
        problemas.addAll(texto("valor", cambio.valor(), LARGO_VALOR));
        if (TipoRecurso.desde(cambio.tipoRecurso()).isEmpty()) {
            problemas.add("tipoRecurso debe ser uno de " + List.of(TipoRecurso.values()));
        }
        if (cambio.versionBase() == null || cambio.versionBase() < 0) {
            problemas.add("versionBase es obligatoria y no puede ser negativa");
        }
        if (cambio.selladoEn() == null) {
            problemas.add("selladoEn es obligatorio");
        }
        return problemas;
    }

    /** RN-04: el mismo campo del mismo recurso no puede venir dos veces en un lote. */
    private static List<String> camposRepetidos(List<CambioSolicitado> cambios) {
        Map<String, Long> veces = cambios.stream()
                .filter(c -> c != null && c.agregadoId() != null && c.campo() != null)
                .collect(Collectors.groupingBy(c -> c.agregadoId() + "#" + c.campo(), Collectors.counting()));
        return veces.entrySet().stream()
                .filter(entrada -> entrada.getValue() > 1)
                .map(entrada -> "el campo " + entrada.getKey() + " viene repetido en el lote")
                .sorted()
                .toList();
    }

    private static LoteSincronizacion construir(SolicitudSincronizacion solicitud) {
        Function<CambioSolicitado, CambioClinico> aDominio = c -> new CambioClinico(c.agregadoId(),
                TipoRecurso.desde(c.tipoRecurso()).orElseThrow(), c.campo(), c.valor(), c.versionBase(), c.selladoEn());
        return new LoteSincronizacion(new LlaveIdempotencia(solicitud.llave()), solicitud.centroId(),
                solicitud.actorId(), solicitud.cambios().stream().map(aDominio).toList());
    }
}
