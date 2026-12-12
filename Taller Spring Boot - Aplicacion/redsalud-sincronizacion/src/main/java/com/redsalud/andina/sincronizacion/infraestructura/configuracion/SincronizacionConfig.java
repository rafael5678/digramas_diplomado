package com.redsalud.andina.sincronizacion.infraestructura.configuracion;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.PublicarEventosPendientes;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SincronizarLote;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.BandejaDeSalida;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.PublicadorDeEventos;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RegistroDeLlaves;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RepositorioEstados;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.UnidadDeTrabajo;
import com.redsalud.andina.sincronizacion.aplicacion.servicios.PublicarEventosPendientesService;
import com.redsalud.andina.sincronizacion.aplicacion.servicios.SincronizarLoteService;
import com.redsalud.andina.sincronizacion.aplicacion.validacion.ValidadorDeSolicitud;
import com.redsalud.andina.sincronizacion.dominio.ProcesadorDeLote;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Ensambla el módulo: aquí, y solo aquí, se conectan los casos de uso con sus adaptadores (inyección de
 * dependencias). El dominio y la aplicación no saben que Spring existe.
 * Conecta los puertos de aplicación con adaptadores JPA y mensajería sin
 * contaminar el dominio con Spring o SQL.
 */
@Configuration
public class SincronizacionConfig {

    @Bean
    Clock relojSincronizacion() {
        return Clock.systemUTC();
    }

    @Bean
    UnidadDeTrabajo unidadDeTrabajoSincronizacion(PlatformTransactionManager transacciones) {
        return new UnidadDeTrabajoTransaccional(new TransactionTemplate(transacciones));
    }

    @Bean
    SincronizarLote sincronizarLote(RepositorioEstados estados, RegistroDeLlaves llaves, BandejaDeSalida bandeja,
                                    UnidadDeTrabajo unidadDeTrabajo, Clock reloj) {
        ProcesadorDeLote procesador = new ProcesadorDeLote(() -> UUID.randomUUID().toString(), reloj);
        return new SincronizarLoteService(new ValidadorDeSolicitud(), procesador, estados, llaves, bandeja,
                unidadDeTrabajo, reloj);
    }

    @Bean
    PublicarEventosPendientes publicarEventosPendientes(BandejaDeSalida bandeja, PublicadorDeEventos publicador,
                                                        UnidadDeTrabajo unidadDeTrabajo, Clock reloj) {
        return new PublicarEventosPendientesService(bandeja, publicador, unidadDeTrabajo, reloj);
    }
}
