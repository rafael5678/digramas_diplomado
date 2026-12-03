package com.redsalud.andina.entrada;

import com.redsalud.andina.comun.Actor;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.Invalido;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.LlaveReutilizada;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.Procesado;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.ReintentarMasTarde;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.Repetido;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SolicitudSincronizacion;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SolicitudSincronizacion.CambioSolicitado;
import com.redsalud.andina.sincronizacion.dominio.ResultadoCambio;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Contrato HTTP de {@code POST /api/sync}: los JSON de entrada y salida y la traducción de cada resultado a su
 * código. Funciones puras y sin estado: se pueden probar sin levantar el servidor.
 */
public final class SincronizacionHttp {

    static final String REPETIDO = "Idempotent-Replayed";

    private SincronizacionHttp() {
    }

    /** Cuerpo de entrada. */
    public record LoteRequest(List<CambioRequest> cambios) {
    }

    public record CambioRequest(String agregadoId, String tipoRecurso, String campo, String valor, Long versionBase,
                                Instant selladoEn) {
    }

    /**
     * Cuerpo de un lote procesado o repetido: un resultado por cambio, en el mismo orden. Es IDÉNTICO en la
     * primera respuesta y en cada reintento; si fue repetido lo dice la cabecera {@code Idempotent-Replayed}.
     */
    public record RespuestaLote(String llave, List<ResultadoCambio> resultados) {
    }

    /** Cuerpo de error: un mensaje y, si aplica, la lista completa de motivos. */
    public record RespuestaError(String error, List<String> motivos) {
    }

    static SolicitudSincronizacion aSolicitud(String llave, Actor actor, LoteRequest lote) {
        List<CambioSolicitado> cambios = Optional.ofNullable(lote)
                .map(LoteRequest::cambios)
                .orElse(List.of())
                .stream()
                .map(SincronizacionHttp::aCambio)
                .toList();
        return new SolicitudSincronizacion(llave, actor.centroId(), actor.id(), cambios);
    }

    private static CambioSolicitado aCambio(CambioRequest cambio) {
        return cambio == null ? null : new CambioSolicitado(cambio.agregadoId(), cambio.tipoRecurso(), cambio.campo(),
                cambio.valor(), cambio.versionBase(), cambio.selladoEn());
    }

    /**
     * Tabla de la sección 3 de la SPEC. El {@code switch} es exhaustivo sobre un tipo {@code sealed}: si mañana
     * se agrega un resultado nuevo, esto no compila hasta decidir su código HTTP.
     */
    static ResponseEntity<Object> aRespuesta(ResultadoSincronizacion resultado) {
        return switch (resultado) {
            case Procesado procesado -> lote(procesado.todosRechazados() ? HttpStatus.CONFLICT : HttpStatus.CREATED,
                    procesado, false);
            case Repetido repetido -> lote(repetido.original().todosRechazados() ? HttpStatus.CONFLICT : HttpStatus.OK,
                    repetido.original(), true);
            case LlaveReutilizada reutilizada -> ResponseEntity.unprocessableEntity().body(new RespuestaError(
                    "la Idempotency-Key " + reutilizada.llave() + " ya se usó con otro lote", List.of()));
            case Invalido invalido -> ResponseEntity.badRequest().body(
                    new RespuestaError("el lote no cumple el contrato", invalido.motivos()));
            case ReintentarMasTarde reintentar -> ResponseEntity.status(HttpStatus.CONFLICT)
                    .header(HttpHeaders.RETRY_AFTER, "1")
                    .body(new RespuestaError("otra petición está aplicando este lote o este recurso; "
                            + "reenvíe el mismo lote con la misma llave", List.of()));
        };
    }

    private static ResponseEntity<Object> lote(HttpStatus estado, Procesado procesado, boolean repetido) {
        return ResponseEntity.status(estado)
                .header(REPETIDO, Boolean.toString(repetido))
                .body(new RespuestaLote(procesado.llave(), procesado.resultados()));
    }
}
