package com.redsalud.andina;

import static org.assertj.core.api.Assertions.assertThat;

import com.redsalud.andina.auditoria.application.AuditoriaService;
import com.redsalud.andina.historial.adapter.LegadoSoapSimulado;
import com.redsalud.andina.interconsulta.application.InterconsultaService;
import com.redsalud.andina.receta.application.ColaFarmacia;
import com.redsalud.andina.receta.application.DespachoOutbox;
import com.redsalud.andina.comun.CambioClinicoSincronizado;
import com.redsalud.andina.sincronizacion.aplicacion.puertos.entrada.PublicarEventosPendientes;
import com.redsalud.andina.teleconsulta.application.ConsumidorCambiosClinicos;
import com.redsalud.andina.teleconsulta.persistence.EpisodioRepositorio;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestTemplate;

/**
 * Pruebas de INTEGRACIÓN: arrancan la aplicación completa (los nueve módulos, H2 y Flyway) en un puerto al
 * azar y le hacen peticiones HTTP reales, como lo haría un centro de salud.
 *
 * <p>Cada prueba demuestra una decisión de arquitectura del taller.</p>
 */
// RANDOM_PORT: levanta el servidor web real en un puerto libre.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EsqueletoTest {

    @LocalServerPort // Spring escribe aquí el puerto que eligió.
    int puerto;

    // Beans de los módulos, para revisar el efecto de cada petición por dentro.
    @Autowired
    InterconsultaService interconsulta;

    @Autowired
    AuditoriaService auditoria;

    @Autowired
    LegadoSoapSimulado legado;

    @Autowired
    DespachoOutbox despacho;

    @Autowired
    ColaFarmacia farmacia;

    @Autowired
    EpisodioRepositorio episodios;

    @Autowired
    PublicarEventosPendientes publicarEventos; // El caso de uso que la tarea programada llama cada 5 s.

    @Autowired
    ConsumidorCambiosClinicos consumidor;

    @Autowired
    TestRestTemplate http; // A diferencia de RestTemplate, no lanza excepción en 4xx: se revisa el código.

    @Autowired
    JdbcTemplate jdbc; // Para mirar las tablas directamente.

    /** Eventos entre módulos: Agenda reserva → Interconsulta pasa a AGENDADA y Auditoría registra el acceso. */
    @Test
    void reservarUnCupoPasaLaInterconsultaAAgendada() {
        post("/api/agenda/cupos/cupo-1/reservas", "{\"pacienteId\":\"p-1\"}");
        assertThat(interconsulta.estadoDe("cupo-1")).isEqualTo("AGENDADA");
        assertThat(auditoria.cantidad()).isPositive();
    }

    /** Degradación del legado (ADR-002): con el legado caído la API responde 200 y marca VENCIDO, no 500. */
    @Test
    void siElLegadoCaeElHistorialSigueRespondiendo() {
        legado.caido(true); // Se "apaga" el legado simulado.
        ResponseEntity<String> respuesta = intercambio("/api/historial/p-9", HttpMethod.GET, null);
        assertThat(respuesta.getStatusCode().value()).isEqualTo(200);
        assertThat(respuesta.getHeaders().getFirst("X-Data-Freshness")).isEqualTo("VENCIDO");
        assertThat(respuesta.getBody()).contains("sin copia disponible");
    }

    /** Outbox: la receta firmada sale UNA vez hacia farmacia y la fila del outbox se borra. */
    @Test
    void laRecetaFirmadaSalePorElOutboxYSeBorra() {
        // Solo el especialista del cupo puede firmar (AC-02): primero el médico rural reserva su cupo para el
        // paciente y el especialista cierra el episodio; después el mismo especialista firma.
        String cupo = nuevoId("cupo");
        String episodio = nuevoId("ep");
        post("/api/agenda/cupos/" + cupo + "/reservas", "{\"pacienteId\":\"p-1\",\"especialistaId\":\"esp-1\"}");
        intercambioComo(especialista("esp-1"), "/api/teleconsulta/episodios/" + episodio + "/cierre",
                "{\"cupoId\":\"" + cupo + "\"}");
        intercambioComo(especialista("esp-1"), "/api/recetas", "{\"episodioId\":\"" + episodio + "\"}");
        // Se llama el despacho a mano (en pruebas el @Scheduled está configurado cada 1 hora).
        assertThat(despacho.despachar()).isPositive();
        assertThat(farmacia.mensajes()).anyMatch(mensaje -> mensaje.endsWith("|" + episodio));
        assertThat(despacho.despachar()).isZero(); // Segunda pasada: ya no queda nada, no se duplica.
    }

    // ---------------------------------------------------------------------------------------------------
    // Sincronización offline (docs/SPEC-sincronizacion.md, sección 11). Cada prueba usa ids nuevos, así no
    // depende del orden ni de lo que dejaron las otras en la base compartida.
    // ---------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("RN-08 · El mismo lote dos veces: 201 y 200, cuerpo idéntico, se aplica y se publica una vez")
    void elMismoLoteDosVecesSeAplicaUnaSolaVez() {
        String episodio = nuevoId("ep");
        String llave = nuevoId("lote");
        String lote = nota(episodio, "Paciente estable", "2026-11-28T10:00:00Z");

        ResponseEntity<String> primera = sincronizar(llave, lote);
        ResponseEntity<String> segunda = sincronizar(llave, lote);

        assertThat(primera.getStatusCode().value()).isEqualTo(201);
        assertThat(segunda.getStatusCode().value()).isEqualTo(200);
        assertThat(segunda.getBody()).isEqualTo(primera.getBody());
        assertThat(primera.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("false");
        assertThat(segunda.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("true");
        assertThat(primera.getBody()).contains("\"estado\":\"APLICADO\"");
        assertThat(contar("select count(*) from sincronizacion.evento_saliente where agregado_id = ?", episodio)).isEqualTo(1);

        publicarEventos.ejecutar(100); // Lo que haría la tarea programada.

        assertThat(episodios.existsById(episodio)).isTrue(); // Teleconsulta recibió el evento.
        assertThat(contar("select count(*) from sincronizacion.evento_saliente where agregado_id = ? and estado = 'PENDIENTE'",
                episodio)).isZero();
    }

    @Test
    @DisplayName("RN-02/RN-06 · Lote vacío o sin cuerpo: 400 con el motivo, sin llave ni eventos")
    void unLoteVacioSeRechazaSinGuardarNada() {
        String llave = nuevoId("lote");

        ResponseEntity<String> sinCuerpo = sincronizar(llave, null);
        ResponseEntity<String> sinCambios = sincronizar(llave, "{\"cambios\":[]}");

        assertThat(sinCuerpo.getStatusCode().value()).isEqualTo(400);
        assertThat(sinCambios.getStatusCode().value()).isEqualTo(400);
        assertThat(sinCambios.getBody()).contains("no trae cambios");
        assertThat(contar("select count(*) from sincronizacion.llave_idempotencia where clave = ?", llave)).isZero();
    }

    @Test
    @DisplayName("RN-01 · Sin Idempotency-Key: 400 con el motivo")
    void sinLlaveDa400() {
        ResponseEntity<String> respuesta = sincronizar(null, nota(nuevoId("ep"), "Estable", "2026-11-28T10:00:00Z"));

        assertThat(respuesta.getStatusCode().value()).isEqualTo(400);
        assertThat(respuesta.getBody()).contains("Idempotency-Key");
    }

    @Test
    @DisplayName("RN-09 · La misma llave con otro contenido: 422, no se devuelve la respuesta de otro lote")
    void unaLlaveReutilizadaConOtroLoteDa422() {
        String episodio = nuevoId("ep");
        String llave = nuevoId("lote");
        sincronizar(llave, nota(episodio, "Estable", "2026-11-28T10:00:00Z"));

        ResponseEntity<String> reutilizada = sincronizar(llave, nota(episodio, "Grave", "2026-11-28T10:00:00Z"));

        assertThat(reutilizada.getStatusCode().value()).isEqualTo(422);
    }

    @Test
    @DisplayName("RN-12 · Cupo editado sobre una versión vieja: 409 y Auditoría registra el rechazo")
    void unCupoDesactualizadoSeRechazaYSeAudita() {
        String cupo = nuevoId("cupo");
        assertThat(sincronizar(nuevoId("lote"), cupo(cupo, "RESERVADO", 0)).getStatusCode().value()).isEqualTo(201);

        ResponseEntity<String> desactualizado = sincronizar(nuevoId("lote"), cupo(cupo, "RESERVADO-OTRO", 0));
        publicarEventos.ejecutar(100);

        assertThat(desactualizado.getStatusCode().value()).isEqualTo(409);
        assertThat(desactualizado.getBody()).contains("CONFLICTO_DE_VERSION");
        assertThat(auditoria.accesos())
                .anyMatch(acceso -> !acceso.permitido() && acceso.recurso().equals("cupo:" + cupo));
    }

    @Test
    @DisplayName("RN-13 · Notas en orden alterado: gana la más reciente y Auditoría guarda los dos valores")
    void lasNotasSeFusionanYAuditanAmbosValores() {
        String episodio = nuevoId("ep");
        // Llega primero la edición NUEVA del hospital y después la VIEJA del centro que estuvo sin red.
        sincronizar(nuevoId("lote"), nota(episodio, "Apendicitis", "2026-11-28T10:05:00Z"));
        ResponseEntity<String> vieja = sincronizar(nuevoId("lote"), nota(episodio, "Dolor abdominal", "2026-11-28T10:00:00Z"));
        publicarEventos.ejecutar(100);

        assertThat(vieja.getStatusCode().value()).isEqualTo(201);
        assertThat(vieja.getBody()).contains("FUSIONADO");
        assertThat(jdbc.queryForObject("select valor from sincronizacion.estado_campo where agregado_id = ? and nombre = 'notas'",
                String.class, episodio)).isEqualTo("Apendicitis");
        assertThat(auditoria.conflictos()).anyMatch(conflicto -> conflicto.agregado().equals(episodio + "#notas")
                && conflicto.guardado().equals("Apendicitis") && conflicto.llegado().equals("Dolor abdominal"));
    }

    @Test
    @DisplayName("RN-20 · El consumidor descarta un evento repetido usando una tabla, no memoria")
    void elConsumidorDescartaUnEventoRepetido() {
        String episodio = nuevoId("ep");
        CambioClinicoSincronizado evento = new CambioClinicoSincronizado(nuevoId("evt"), episodio, "NOTA_CLINICA",
                "notas", "Estable", 1, "medico-1", true);

        consumidor.alSincronizar(evento);
        consumidor.alSincronizar(evento); // Entrega repetida (at-least-once).

        assertThat(contar("select count(*) from teleconsulta.evento_procesado where evento_id = ?", evento.eventoId()))
                .isEqualTo(1);
        assertThat(episodios.existsById(episodio)).isTrue();
    }

    private ResponseEntity<String> sincronizar(String llave, String cuerpo) {
        HttpHeaders cabeceras = headers();
        if (llave != null) {
            cabeceras.set("Idempotency-Key", llave);
        }
        return http.exchange("/api/sync", HttpMethod.POST, new HttpEntity<>(cuerpo, cabeceras), String.class);
    }

    private static String nota(String episodio, String valor, String sello) {
        return cambio(episodio, "NOTA_CLINICA", "notas", valor, 0, sello);
    }

    private static String cupo(String cupo, String estado, long versionBase) {
        return cambio(cupo, "CUPO", "estado", estado, versionBase, "2026-11-28T10:00:00Z");
    }

    private static String cambio(String agregado, String tipo, String campo, String valor, long versionBase, String sello) {
        return """
                {"cambios":[{"agregadoId":"%s","tipoRecurso":"%s","campo":"%s","valor":"%s","versionBase":%d,"selladoEn":"%s"}]}
                """.formatted(agregado, tipo, campo, valor, versionBase, sello);
    }

    private long contar(String sql, Object... parametros) {
        return jdbc.queryForObject(sql, Long.class, parametros);
    }

    private static String nuevoId(String prefijo) {
        return prefijo + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void post(String ruta, String cuerpo) {
        intercambio(ruta, HttpMethod.POST, cuerpo);
    }

    private ResponseEntity<String> intercambio(String ruta, HttpMethod metodo, String cuerpo) {
        RestTemplate cliente = new RestTemplate();
        return cliente.exchange("http://localhost:" + puerto + ruta, metodo, new HttpEntity<>(cuerpo, headers()), String.class);
    }

    private void intercambioComo(HttpHeaders cabeceras, String ruta, String cuerpo) {
        new RestTemplate().exchange("http://localhost:" + puerto + ruta, HttpMethod.POST, new HttpEntity<>(cuerpo, cabeceras),
                String.class);
    }

    /** Cabeceras de un especialista (sin centro rural). */
    private static HttpHeaders especialista(String id) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Actor", id);
        headers.set("X-Rol", "ESPECIALISTA");
        headers.set("Content-Type", "application/json");
        return headers;
    }

    /** Cabeceras de un médico rural del centro 3 (las que pide Acceso). */
    private HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Actor", "medico-1");
        headers.set("X-Rol", "MEDICO_RURAL");
        headers.set("X-Centro", "centro-3");
        headers.set("Content-Type", "application/json");
        return headers;
    }
}
