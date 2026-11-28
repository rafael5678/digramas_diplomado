package com.redsalud.andina.sincronizacion.aplicacion;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.BandejaDeSalida;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.ConcurrenciaDetectada;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.PublicadorDeEventos;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RegistroDeLlaves;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RepositorioEstados;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.UnidadDeTrabajo;
import com.redsalud.andina.sincronizacion.dominio.EstadoClinico;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico;
import com.redsalud.andina.sincronizacion.dominio.LlaveIdempotencia;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Dobles de prueba de los puertos de salida, en memoria. Imitan lo que importa de la base de datos: llaves
 * únicas que fallan al duplicarse y transacciones que se deshacen COMPLETAS si algo falla.
 */
final class EnMemoria {

    /** Lo que "lanza la base de datos" ante una llave primaria duplicada o un bloqueo optimista. */
    static final class ViolacionDeUnicidad extends RuntimeException {
    }

    // ---- "Tablas" ----
    final Map<String, EstadoClinico> estados = new HashMap<>();
    final Map<String, RegistroDeLlaves.LlaveProcesada> llaves = new HashMap<>();
    final Map<String, RegistroDeLlaves.LlaveProcesada> llavesDeOtraInstancia = new HashMap<>();
    final LinkedHashMap<String, EventoClinico> bandeja = new LinkedHashMap<>();
    final Set<String> publicados = new HashSet<>();
    final Map<String, Integer> intentos = new HashMap<>();

    // ---- Ganchos para simular carreras ----
    Runnable antesDeRegistrarLlave = () -> { };
    boolean bloqueoOptimistaAlGuardar;

    final RepositorioEstados repositorio = new RepositorioEstados() {
        public Optional<EstadoClinico> buscar(String agregadoId) {
            return Optional.ofNullable(estados.get(agregadoId));
        }

        public void guardar(EstadoClinico estado) {
            if (bloqueoOptimistaAlGuardar) {
                throw new ViolacionDeUnicidad();
            }
            estados.put(estado.agregadoId(), estado);
        }
    };

    final RegistroDeLlaves registro = new RegistroDeLlaves() {
        public Optional<LlaveProcesada> buscar(LlaveIdempotencia llave) {
            return Optional.ofNullable(llaves.getOrDefault(llave.valor(), llavesDeOtraInstancia.get(llave.valor())));
        }

        public void registrar(LlaveProcesada llave) {
            antesDeRegistrarLlave.run();
            String clave = llave.llave().valor();
            if (llaves.containsKey(clave) || llavesDeOtraInstancia.containsKey(clave)) {
                throw new ViolacionDeUnicidad();
            }
            llaves.put(clave, llave);
        }
    };

    final BandejaDeSalida salida = new BandejaDeSalida() {
        public void guardar(List<EventoClinico> eventos) {
            eventos.forEach(evento -> bandeja.put(evento.eventoId(), evento));
        }

        public List<EventoPendiente> pendientes(int maximo) {
            return bandeja.values().stream()
                    .filter(evento -> !publicados.contains(evento.eventoId()))
                    .limit(maximo)
                    .map(evento -> new EventoPendiente(evento, intentos.getOrDefault(evento.eventoId(), 0)))
                    .toList();
        }

        public void marcarPublicado(String eventoId, Instant publicadoEn) {
            publicados.add(eventoId);
        }

        public void registrarFallo(String eventoId, String error) {
            intentos.merge(eventoId, 1, Integer::sum);
        }
    };

    /** Copia las "tablas" al empezar y las restaura si el trabajo falla, como un ROLLBACK. */
    final UnidadDeTrabajo unidadDeTrabajo = new UnidadDeTrabajo() {
        public <T> T enTransaccion(Supplier<T> trabajo) {
            Map<String, EstadoClinico> e = new HashMap<>(estados);
            Map<String, RegistroDeLlaves.LlaveProcesada> l = new HashMap<>(llaves);
            LinkedHashMap<String, EventoClinico> b = new LinkedHashMap<>(bandeja);
            try {
                return trabajo.get();
            } catch (RuntimeException falla) {
                estados.clear();
                estados.putAll(e);
                llaves.clear();
                llaves.putAll(l);
                bandeja.clear();
                bandeja.putAll(b);
                throw falla instanceof ViolacionDeUnicidad ? new ConcurrenciaDetectada(falla) : falla;
            }
        }
    };

    /** Publicador que registra lo entregado y puede fallar a pedido. */
    static final class PublicadorFalso implements PublicadorDeEventos {
        final List<EventoClinico> entregados = new ArrayList<>();
        final Set<String> recursosCaidos = new HashSet<>();

        public void publicar(EventoClinico evento) {
            if (recursosCaidos.contains(evento.agregadoId())) {
                throw new IllegalStateException("cola caída");
            }
            entregados.add(evento);
        }
    }
}
