package com.redsalud.andina.sincronizacion.infraestructura.programacion;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.PublicarEventosPendientes;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ReportePublicacion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * ADAPTADOR DE ENTRADA PROGRAMADO · Lo que faltaba: sin esto, nadie vaciaba el outbox en producción y los
 * eventos se quedaban PENDIENTES para siempre (solo la prueba llamaba al publicador a mano).
 *
 * <p>{@code fixedDelay}: la siguiente pasada empieza N ms después de que TERMINA la anterior, así dos pasadas
 * nunca se solapan en la misma instancia. {@code initialDelay}: la primera espera lo mismo, para no competir con
 * el arranque. Requiere {@code @EnableScheduling} en {@code RedSaludApplication}.</p>
 */
@Component
public class PublicacionProgramada {

    private static final Logger LOG = LoggerFactory.getLogger(PublicacionProgramada.class);

    private final PublicarEventosPendientes publicar;
    private final int tamanoDeLote;

    public PublicacionProgramada(PublicarEventosPendientes publicar,
                                 @Value("${redsalud.sincronizacion.publicacion.lote:100}") int tamanoDeLote) {
        this.publicar = publicar;
        this.tamanoDeLote = tamanoDeLote;
    }

    @Scheduled(fixedDelayString = "${redsalud.sincronizacion.publicacion.pausa-ms:5000}",
            initialDelayString = "${redsalud.sincronizacion.publicacion.pausa-ms:5000}")
    public void publicarPendientes() {
        ReportePublicacion reporte = publicar.ejecutar(tamanoDeLote);
        if (reporte.fallidos() > 0) {
            LOG.warn("Outbox de sincronización: {} publicados, {} fallidos, {} postergados",
                    reporte.publicados(), reporte.fallidos(), reporte.postergados());
        } else if (reporte.publicados() > 0) {
            LOG.debug("Outbox de sincronización: {} publicados", reporte.publicados());
        }
    }
}
