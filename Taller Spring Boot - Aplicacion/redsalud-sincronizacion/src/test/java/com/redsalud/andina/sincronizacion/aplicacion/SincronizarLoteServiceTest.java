package com.redsalud.andina.sincronizacion.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.LlaveReutilizada;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.Procesado;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.ReintentarMasTarde;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.ResultadoSincronizacion.Repetido;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SolicitudSincronizacion;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.SolicitudSincronizacion.CambioSolicitado;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.salida.RegistroDeLlaves.LlaveProcesada;
import com.redsalud.andina.sincronizacion.aplicacion.servicios.SincronizarLoteService;
import com.redsalud.andina.sincronizacion.aplicacion.validacion.ValidadorDeSolicitud;
import com.redsalud.andina.sincronizacion.dominio.Datos;
import com.redsalud.andina.sincronizacion.dominio.EstadoCambio;
import com.redsalud.andina.sincronizacion.dominio.Huella;
import com.redsalud.andina.sincronizacion.dominio.LlaveIdempotencia;
import com.redsalud.andina.sincronizacion.dominio.LoteSincronizacion;
import com.redsalud.andina.sincronizacion.dominio.ProcesadorDeLote;
import com.redsalud.andina.sincronizacion.dominio.ResultadoCambio;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SincronizarLoteServiceTest {

    private EnMemoria bd;
    private SincronizarLoteService servicio;

    @BeforeEach
    void preparar() {
        bd = new EnMemoria();
        servicio = new SincronizarLoteService(new ValidadorDeSolicitud(), new ProcesadorDeLote(Datos.ids(), Datos.RELOJ),
                bd.repositorio, bd.registro, bd.salida, bd.unidadDeTrabajo, Datos.RELOJ);
    }

    private static SolicitudSincronizacion nota(String llave, String episodio, String valor) {
        return new SolicitudSincronizacion(llave, "centro-1", "medico-1",
                List.of(new CambioSolicitado(episodio, "NOTA_CLINICA", "notas", valor, 0L, Datos.T1)));
    }

    private static SolicitudSincronizacion cupo(String llave, String valor, long versionBase) {
        return new SolicitudSincronizacion(llave, "centro-1", "medico-1",
                List.of(new CambioSolicitado("CUPO-7", "CUPO", "estado", valor, versionBase, Datos.T1)));
    }

    @Test
    @DisplayName("RN-08 · Tres envíos del mismo lote: se aplica una vez y las tres respuestas coinciden")
    void tresEnviosDelMismoLote() {
        ResultadoSincronizacion primero = servicio.ejecutar(nota("K1", "ep-1", "Estable"));
        ResultadoSincronizacion segundo = servicio.ejecutar(nota("K1", "ep-1", "Estable"));
        ResultadoSincronizacion tercero = servicio.ejecutar(nota("K1", "ep-1", "Estable"));

        Procesado original = assertInstanceOf(Procesado.class, primero);
        assertEquals(original, assertInstanceOf(Repetido.class, segundo).original());
        assertEquals(original, assertInstanceOf(Repetido.class, tercero).original());
        assertEquals(1L, bd.estados.get("ep-1").version());
        assertEquals(1, bd.bandeja.size());
    }

    @Test
    @DisplayName("RN-06 · Un lote vacío no guarda la llave ni produce eventos")
    void loteVacioNoGuardaNada() {
        ResultadoSincronizacion resultado = servicio.ejecutar(new SolicitudSincronizacion("K1", "centro-1", "medico-1", List.of()));

        assertInstanceOf(ResultadoSincronizacion.Invalido.class, resultado);
        assertTrue(bd.llaves.isEmpty());
        assertTrue(bd.bandeja.isEmpty());
    }

    @Test
    @DisplayName("RN-09 · La misma llave con otro contenido: LlaveReutilizada, sin efectos")
    void llaveReutilizada() {
        servicio.ejecutar(nota("K1", "ep-1", "Estable"));

        ResultadoSincronizacion resultado = servicio.ejecutar(nota("K1", "ep-1", "Grave"));

        assertInstanceOf(LlaveReutilizada.class, resultado);
        assertEquals("Estable", bd.estados.get("ep-1").valorDe("notas").orElseThrow().valor());
        assertEquals(1, bd.bandeja.size());
    }

    @Test
    @DisplayName("RN-11 · Carrera con la misma llave: se devuelve la respuesta ganadora y nada de este intento queda")
    void carreraConLaMismaLlave() {
        SolicitudSincronizacion solicitud = nota("K1", "ep-1", "Estable");
        LoteSincronizacion mismoLote = Datos.lote("K1", "centro-1", Datos.nota("ep-1", "Estable", Datos.T1));
        List<ResultadoCambio> ganadora = List.of(new ResultadoCambio("ep-1", "notas", EstadoCambio.APLICADO, 0, 1));
        // Otra instancia confirma la misma llave justo antes de que esta la registre.
        bd.antesDeRegistrarLlave = () -> bd.llavesDeOtraInstancia.put("K1",
                new LlaveProcesada(new LlaveIdempotencia("K1"), Huella.de(mismoLote), ganadora, Datos.T2));

        ResultadoSincronizacion resultado = servicio.ejecutar(solicitud);

        assertEquals(ganadora, assertInstanceOf(Repetido.class, resultado).original().resultados());
        assertTrue(bd.estados.isEmpty());
        assertTrue(bd.bandeja.isEmpty());
    }

    @Test
    @DisplayName("RN-11 · Otro lote modificó el mismo recurso al mismo tiempo: ReintentarMasTarde")
    void carreraSobreElRecurso() {
        bd.bloqueoOptimistaAlGuardar = true;

        ResultadoSincronizacion resultado = servicio.ejecutar(nota("K1", "ep-1", "Estable"));

        assertInstanceOf(ReintentarMasTarde.class, resultado);
        assertTrue(bd.llaves.isEmpty());
    }

    @Test
    @DisplayName("RN-12 · Si todos los cambios se rechazan, el resultado lo dice (HTTP 409)")
    void todosRechazados() {
        servicio.ejecutar(cupo("K1", "RESERVADO", 0));

        Procesado segundo = assertInstanceOf(Procesado.class, servicio.ejecutar(cupo("K2", "RESERVADO-OTRO", 0)));

        assertTrue(segundo.todosRechazados());
        assertEquals(EstadoCambio.CONFLICTO_DE_VERSION, segundo.resultados().get(0).estado());
        assertEquals("RESERVADO", bd.estados.get("CUPO-7").valorDe("estado").orElseThrow().valor());
    }
}
