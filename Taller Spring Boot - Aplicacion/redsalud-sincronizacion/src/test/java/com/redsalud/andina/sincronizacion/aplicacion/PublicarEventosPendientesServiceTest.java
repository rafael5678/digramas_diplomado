package com.redsalud.andina.sincronizacion.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ReportePublicacion;
import com.redsalud.andina.sincronizacion.aplicacion.servicios.PublicarEventosPendientesService;
import com.redsalud.andina.sincronizacion.dominio.Datos;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico;
import com.redsalud.andina.sincronizacion.dominio.EventoClinico.CambioAplicado;
import com.redsalud.andina.sincronizacion.dominio.TipoRecurso;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PublicarEventosPendientesServiceTest {

    private EnMemoria bd;
    private EnMemoria.PublicadorFalso cola;
    private PublicarEventosPendientesService publicador;

    @BeforeEach
    void preparar() {
        bd = new EnMemoria();
        cola = new EnMemoria.PublicadorFalso();
        publicador = new PublicarEventosPendientesService(bd.salida, cola, bd.unidadDeTrabajo, Datos.RELOJ);
    }

    private static EventoClinico evento(String id, String recurso) {
        return new CambioAplicado(id, recurso, TipoRecurso.NOTA_CLINICA, "notas", "v", 1, "centro-1", "medico-1", Datos.T1);
    }

    @Test
    @DisplayName("RN-18 · Publica y marca; la segunda pasada no vuelve a publicar")
    void publicaUnaVez() {
        bd.salida.guardar(List.of(evento("e1", "ep-1"), evento("e2", "ep-2")));

        assertEquals(new ReportePublicacion(2, 0, 0), publicador.ejecutar(10));
        assertEquals(new ReportePublicacion(0, 0, 0), publicador.ejecutar(10));
        assertEquals(2, cola.entregados.size());
    }

    @Test
    @DisplayName("RN-18 · Si la cola falla, el evento queda pendiente con un intento y sale en la siguiente pasada")
    void unFalloNoPierdeElEvento() {
        bd.salida.guardar(List.of(evento("e1", "ep-1")));
        cola.recursosCaidos.add("ep-1");

        assertEquals(new ReportePublicacion(0, 1, 0), publicador.ejecutar(10));
        assertEquals(Integer.valueOf(1), bd.intentos.get("e1"));

        cola.recursosCaidos.clear();
        assertEquals(new ReportePublicacion(1, 0, 0), publicador.ejecutar(10));
    }

    @Test
    @DisplayName("RN-19 · Si falla un evento de un recurso, los siguientes de ESE recurso esperan; los demás siguen")
    void ordenPorRecurso() {
        bd.salida.guardar(List.of(evento("a1", "ep-A"), evento("b1", "ep-B"), evento("a2", "ep-A")));
        cola.recursosCaidos.add("ep-A");

        assertEquals(new ReportePublicacion(1, 1, 1), publicador.ejecutar(10));

        cola.recursosCaidos.clear();
        assertEquals(new ReportePublicacion(2, 0, 0), publicador.ejecutar(10));
        assertEquals(List.of("b1", "a1", "a2"), cola.entregados.stream().map(EventoClinico::eventoId).toList());
    }
}
