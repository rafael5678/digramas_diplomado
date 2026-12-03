package com.redsalud.andina;

import static org.assertj.core.api.Assertions.assertThat;

import com.redsalud.andina.auditoria.application.AuditoriaService;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/**
 * Pruebas de INTEGRACIÓN del control de acceso (docs/SPEC-acceso.md). Cada prueba hace la petición HTTP real
 * con un rol, comprueba el 403 o el 2xx y, en las negaciones, que Auditoría registró el intento.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AutorizacionTest {

    private static final String JSON = "application/json";

    @Autowired
    TestRestTemplate http;

    @Autowired
    AuditoriaService auditoria;

    // ---- Quiénes ----

    private static HttpHeaders como(String actor, String rol, String centro, String red) {
        HttpHeaders cabeceras = new HttpHeaders();
        if (actor != null) {
            cabeceras.set("X-Actor", actor);
        }
        if (rol != null) {
            cabeceras.set("X-Rol", rol);
        }
        if (centro != null) {
            cabeceras.set("X-Centro", centro);
        }
        if (red != null) {
            cabeceras.set("X-Red", red);
        }
        cabeceras.set("Content-Type", JSON);
        return cabeceras;
    }

    private static HttpHeaders medico(String centro) {
        return como("medico-" + centro, "MEDICO_RURAL", centro, null);
    }

    private static HttpHeaders especialista(String id) {
        return como(id, "ESPECIALISTA", null, null);
    }

    private static HttpHeaders gestor(String red) {
        return como("gestor-1", "GESTOR_RED", null, red);
    }

    private static HttpHeaders paciente(String id) {
        return como(id, "PACIENTE", null, null);
    }

    private static HttpHeaders auditor() {
        return como("auditor-1", "AUDITOR", null, null);
    }

    // ---- Cómo ----

    private int post(HttpHeaders quien, String ruta, String cuerpo) {
        return http.exchange(ruta, HttpMethod.POST, new HttpEntity<>(cuerpo, quien), String.class).getStatusCode().value();
    }

    private int get(HttpHeaders quien, String ruta) {
        return http.exchange(ruta, HttpMethod.GET, new HttpEntity<>(null, quien), String.class).getStatusCode().value();
    }

    private static String nuevoId(String prefijo) {
        return prefijo + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Escenario: el médico del centro-3 reserva un cupo de esp-1 para el paciente y esp-1 abre el episodio. */
    private record Atencion(String cupo, String episodio, String paciente) {
    }

    private Atencion atencion() {
        Atencion a = new Atencion(nuevoId("cupo"), nuevoId("ep"), nuevoId("pac"));
        assertThat(post(medico("centro-3"), "/api/agenda/cupos/" + a.cupo() + "/reservas",
                "{\"pacienteId\":\"" + a.paciente() + "\",\"especialistaId\":\"esp-1\"}")).isEqualTo(200);
        assertThat(post(especialista("esp-1"), "/api/teleconsulta/episodios/" + a.episodio() + "/cierre",
                "{\"cupoId\":\"" + a.cupo() + "\"}")).isEqualTo(200);
        return a;
    }

    private boolean auditoriaRegistroLaNegacionDe(String actor) {
        return auditoria.accesos().stream().anyMatch(acceso -> acceso.actorId().equals(actor) && !acceso.permitido());
    }

    // ---- Reglas ----

    @Test
    @DisplayName("Identidad · Sin X-Actor o con un rol inventado: 403 auditado (antes era 400 sin rastro)")
    void identidadInvalida() {
        assertThat(get(como(null, "AUDITOR", null, null), "/api/auditoria")).isEqualTo(403);
        assertThat(get(como("intruso-1", "SUPERUSUARIO", null, null), "/api/auditoria")).isEqualTo(403);
        assertThat(auditoriaRegistroLaNegacionDe("intruso-1")).isTrue();
    }

    @Test
    @DisplayName("AC-RBAC · Gestor de red: 100 % denegado en historial y recetas, y queda en Auditoría")
    void gestorNoLeeHistorialNiRecetas() {
        assertThat(get(gestor("red-andina"), "/api/historial/" + nuevoId("pac"))).isEqualTo(403);
        assertThat(post(gestor("red-andina"), "/api/recetas", "{\"episodioId\":\"ep-x\"}")).isEqualTo(403);
        assertThat(auditoriaRegistroLaNegacionDe("gestor-1")).isTrue();
    }

    @Test
    @DisplayName("AC-RBAC · Paciente: denegado en historial, agenda, recetas y reportes")
    void pacienteDenegadoEnTodoLoAjeno() {
        HttpHeaders paciente = paciente("pac-intruso");
        assertThat(get(paciente, "/api/historial/pac-intruso")).isEqualTo(403);
        assertThat(post(paciente, "/api/agenda/cupos/" + nuevoId("cupo") + "/reservas", "{}")).isEqualTo(403);
        assertThat(post(paciente, "/api/recetas", "{\"episodioId\":\"ep-x\"}")).isEqualTo(403);
        assertThat(get(paciente, "/api/reportes")).isEqualTo(403);
    }

    @Test
    @DisplayName("AC-RBAC · Auditor: consulta la auditoría pero no escribe en agenda, episodio ni receta")
    void auditorSoloConsulta() {
        assertThat(get(auditor(), "/api/auditoria")).isEqualTo(200);
        assertThat(post(auditor(), "/api/agenda/cupos/" + nuevoId("cupo") + "/reservas", "{}")).isEqualTo(403);
        assertThat(post(auditor(), "/api/teleconsulta/episodios/" + nuevoId("ep") + "/cierre", "{}")).isEqualTo(403);
        assertThat(post(auditor(), "/api/recetas", "{\"episodioId\":\"ep-x\"}")).isEqualTo(403);
        assertThat(get(medico("centro-3"), "/api/auditoria")).isEqualTo(403);
    }

    @Test
    @DisplayName("AC-RBAC · El especialista no reserva cupos como centro rural")
    void especialistaNoReserva() {
        assertThat(post(especialista("esp-1"), "/api/agenda/cupos/" + nuevoId("cupo") + "/reservas", "{}")).isEqualTo(403);
    }

    @Test
    @DisplayName("AC-01 · El médico rural reserva para su centro, no para otro")
    void medicoSoloSuCentro() {
        assertThat(post(medico("centro-3"), "/api/agenda/cupos/" + nuevoId("cupo") + "/reservas",
                "{\"pacienteId\":\"p-1\",\"centroId\":\"centro-9\"}")).isEqualTo(403);
        assertThat(post(medico("centro-3"), "/api/agenda/cupos/" + nuevoId("cupo") + "/reservas",
                "{\"pacienteId\":\"p-1\"}")).isEqualTo(200);
        assertThat(auditoriaRegistroLaNegacionDe("medico-centro-3")).isTrue();
    }

    @Test
    @DisplayName("AC-01 · El examen lo adjunta el médico del centro del cupo, no el de otro centro")
    void examenSoloDesdeSuCentro() {
        Atencion a = atencion();
        String ruta = "/api/teleconsulta/episodios/" + a.episodio() + "/examenes";

        assertThat(post(medico("centro-9"), ruta, "{\"nombre\":\"hemograma\"}")).isEqualTo(403);
        assertThat(post(medico("centro-3"), ruta, "{\"nombre\":\"hemograma\"}")).isEqualTo(201);
    }

    @Test
    @DisplayName("AC-02 · Solo el especialista del cupo firma la receta y lee el historial de su paciente")
    void especialistaConRelacionClinica() {
        Atencion a = atencion();
        String receta = "{\"episodioId\":\"" + a.episodio() + "\"}";

        assertThat(post(especialista("esp-2"), "/api/recetas", receta)).isEqualTo(403);
        assertThat(get(especialista("esp-2"), "/api/historial/" + a.paciente())).isEqualTo(403);
        assertThat(post(especialista("esp-1"), "/api/recetas", receta)).isEqualTo(200);
        assertThat(get(especialista("esp-1"), "/api/historial/" + a.paciente())).isEqualTo(200);
    }

    @Test
    @DisplayName("AC-02 · Un especialista no cierra un episodio ajeno mandando el id de un cupo propio")
    void noSeCierraUnEpisodioAjeno() {
        Atencion ajena = atencion(); // Episodio de esp-1.
        String cupoDeEsp2 = nuevoId("cupo");
        post(medico("centro-3"), "/api/agenda/cupos/" + cupoDeEsp2 + "/reservas", "{\"pacienteId\":\"p-2\",\"especialistaId\":\"esp-2\"}");

        assertThat(post(especialista("esp-2"), "/api/teleconsulta/episodios/" + ajena.episodio() + "/cierre",
                "{\"cupoId\":\"" + cupoDeEsp2 + "\"}")).isEqualTo(403);
    }

    @Test
    @DisplayName("AC-03 · El gestor ve interconsultas y reportes de su red, no de otra")
    void gestorSoloSuRed() {
        assertThat(get(gestor("red-andina"), "/api/reportes")).isEqualTo(200);
        assertThat(get(gestor("red-andina"), "/api/interconsultas/" + nuevoId("cupo"))).isEqualTo(200);
        assertThat(get(gestor("red-sur"), "/api/reportes")).isEqualTo(403);
        assertThat(get(gestor(null), "/api/interconsultas/" + nuevoId("cupo"))).isEqualTo(403);
    }

    @Test
    @DisplayName("AC-04 · El paciente entra a su teleconsulta, no a la de otro")
    void pacienteSoloLaSuya() {
        Atencion a = atencion();
        String ruta = "/api/teleconsulta/episodios/" + a.episodio();

        assertThat(get(paciente(a.paciente()), ruta)).isEqualTo(200);
        assertThat(get(paciente("otro-paciente"), ruta)).isEqualTo(403);
    }
}
