package com.redsalud.andina.sincronizacion.aplicacion.servicios;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.Invalido;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.LlaveReutilizada;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.Procesado;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.ReintentarMasTarde;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.Repetido;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SincronizarLote;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SolicitudSincronizacion;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.BandejaDeSalida;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.ConcurrenciaDetectada;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RegistroDeLlaves;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RegistroDeLlaves.LlaveProcesada;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RepositorioEstados;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.UnidadDeTrabajo;
import com.redsalud.andina.sincronizacion.aplicacion.validacion.ValidadorDeSolicitud;
import com.redsalud.andina.sincronizacion.dominio.LoteSincronizacion;
import com.redsalud.andina.sincronizacion.dominio.ProcesadorDeLote;
import com.redsalud.andina.sincronizacion.dominio.ProcesadorDeLote.Procesamiento;
import java.time.Clock;
import java.time.Instant;

/**
 * CASO DE USO · Sincronizar un lote. Orquesta, no decide: valida → abre la transacción → consulta la llave →
 * deja que el dominio decida → guarda todo junto. Las reglas viven en el dominio.
 *
 * <p>No tiene anotaciones de Spring: se ensambla en la infraestructura y se prueba con dobles en memoria.</p>
 */
public final class SincronizarLoteService implements SincronizarLote {

    private final ValidadorDeSolicitud validador;
    private final ProcesadorDeLote procesador;
    private final RepositorioEstados estados;
    private final RegistroDeLlaves llaves;
    private final BandejaDeSalida bandeja;
    private final UnidadDeTrabajo unidadDeTrabajo;
    private final Clock reloj;

    public SincronizarLoteService(ValidadorDeSolicitud validador, ProcesadorDeLote procesador,
                                  RepositorioEstados estados, RegistroDeLlaves llaves, BandejaDeSalida bandeja,
                                  UnidadDeTrabajo unidadDeTrabajo, Clock reloj) {
        this.validador = validador;
        this.procesador = procesador;
        this.estados = estados;
        this.llaves = llaves;
        this.bandeja = bandeja;
        this.unidadDeTrabajo = unidadDeTrabajo;
        this.reloj = reloj;
    }

    @Override
    public ResultadoSincronizacion ejecutar(SolicitudSincronizacion solicitud) {
        // Un lote inválido termina aquí: no abre transacción, no guarda la llave, no produce eventos (RN-06).
        return validador.validar(solicitud).plegar(this::sincronizar, Invalido::new);
    }

    private ResultadoSincronizacion sincronizar(LoteSincronizacion lote) {
        try {
            return unidadDeTrabajo.enTransaccion(() -> llaves.buscar(lote.llave())
                    .map(previa -> responderReintento(previa, lote))
                    .orElseGet(() -> procesarPorPrimeraVez(lote)));
        } catch (ConcurrenciaDetectada carrera) {
            // RN-11: otra petición confirmó antes y esta transacción ya se deshizo ENTERA. Si la ganadora fue
            // la misma llave, se responde con su resultado; si fue otro lote sobre el mismo recurso, a reintentar.
            return unidadDeTrabajo.enTransaccion(() -> llaves.buscar(lote.llave()))
                    .map(ganadora -> responderReintento(ganadora, lote))
                    .orElseGet(() -> new ReintentarMasTarde(lote.llave().valor()));
        }
    }

    /** RN-08 / RN-09: misma huella → la respuesta original; otra huella → la llave se reutilizó. */
    private static ResultadoSincronizacion responderReintento(LlaveProcesada previa, LoteSincronizacion lote) {
        return previa.huella().equals(lote.huella())
                ? new Repetido(new Procesado(lote.llave().valor(), previa.resultados()))
                : new LlaveReutilizada(lote.llave().valor());
    }

    /** RN-10: estados, eventos y llave en la misma transacción. */
    private ResultadoSincronizacion procesarPorPrimeraVez(LoteSincronizacion lote) {
        Procesamiento procesamiento = procesador.procesar(lote, estados::buscar);

        procesamiento.estadosModificados().forEach(estados::guardar);
        if (!procesamiento.eventos().isEmpty()) {
            bandeja.guardar(procesamiento.eventos());
        }
        llaves.registrar(new LlaveProcesada(lote.llave(), lote.huella(), procesamiento.resultados(), Instant.now(reloj)));

        return new Procesado(lote.llave().valor(), procesamiento.resultados());
    }
}
