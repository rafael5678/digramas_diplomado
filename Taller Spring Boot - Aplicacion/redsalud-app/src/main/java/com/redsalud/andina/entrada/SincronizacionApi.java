package com.redsalud.andina.entrada;

import com.redsalud.andina.acceso.application.AccesoService;
import com.redsalud.andina.acceso.politica.Accion;
import com.redsalud.andina.acceso.politica.ContextoDelRecurso;
import com.redsalud.andina.comun.Actor;
import com.redsalud.andina.entrada.SincronizacionHttp.LoteRequest;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SincronizarLote;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * RF-09 · SINCRONIZACIÓN OFFLINE: el centro envía el lote de cambios que hizo sin conexión.
 *
 * <p>Adaptador de entrada HTTP: no decide nada. Identifica al actor (Acceso), arma la solicitud, llama al caso
 * de uso y traduce su resultado tipado a HTTP con {@link SincronizacionHttp}. El contrato completo está en
 * {@code docs/SPEC-sincronizacion.md}.</p>
 *
 * <p>La llave y el cuerpo son opcionales a nivel de Spring a propósito: si faltan, el caso de uso responde
 * 400 con TODOS los motivos, en vez del error genérico de Spring. Antes de eso, Acceso autoriza (403).</p>
 */
@RestController
@RequestMapping("/api")
public class SincronizacionApi {

    private final AccesoService acceso;
    private final SincronizarLote sincronizarLote;

    public SincronizacionApi(AccesoService acceso, SincronizarLote sincronizarLote) {
        this.acceso = acceso;
        this.sincronizarLote = sincronizarLote;
    }

    @PostMapping("/sync")
    public ResponseEntity<Object> sincronizar(@RequestHeader HttpHeaders cabeceras,
                                              @RequestBody(required = false) LoteRequest lote) {
        // El filtro JWT ya validó el Bearer; aquí se transforma esa identidad
        // autenticada en el actor de negocio usado por las reglas de acceso.
        Actor actor = Identidad.de(acceso, cabeceras);
        // RF-09: solo el MEDICO_RURAL sincroniza, y solo los cambios de su propio centro (AC-01).
        acceso.autorizar(actor, Accion.SINCRONIZAR, ContextoDelRecurso.ninguno().delCentro(actor.centroId()));
        String llave = cabeceras.getFirst("Idempotency-Key");
        // La llave viaja separada del JSON para que los reintentos del cliente
        // puedan reconocerse aunque el lote sea enviado nuevamente.
        return SincronizacionHttp.aRespuesta(
                sincronizarLote.ejecutar(SincronizacionHttp.aSolicitud(llave, actor, lote)));
    }
}
