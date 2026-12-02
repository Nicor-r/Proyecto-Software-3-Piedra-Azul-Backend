package com.piedrazul.api.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.piedrazul.api.iam.provider.IdentityProvider;

import com.jayway.jsonpath.JsonPath;

/**
 * Prueba de integración de RF6 (cancelar cita), del agendamiento y del CR-01 (plazo de
 * cancelación configurable): levanta la aplicación completa con un servidor HTTP real y
 * una base PostgreSQL real (perfil {@code it}).
 *
 * <p>
 * Cubre lo que las pruebas unitarias con mocks no pueden demostrar: el índice único
 * parcial en PostgreSQL, los interceptores de autorización y el flujo completo
 * controlador → servicio → base de datos. Se ejecuta con {@code mvn verify}.
 * </p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("it")
class CitasPostgresIT {

    private static final String MEDICO = "doc-1";
    private static final String ADMIN_EMAIL = "admin@piedrazul.com";
    private static final String ADMIN_CLAVE = "admin123";

    private record Respuesta(int status, String cuerpo) {
        String campo(String ruta) {
            return JsonPath.read(cuerpo, ruta).toString();
        }
    }

    /**
     * Keycloak es un sistema externo: aquí se sustituye por un doble para que el
     * registro de pacientes no dependa de que haya un servidor de identidad
     * disponible en la prueba.
     */
    @MockitoBean
    private IdentityProvider identityProvider;

    @Value("${local.server.port}")
    private int puerto;

    @Autowired
    private JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();

    /**
     * Día hábil dentro de la ventana de agendamiento, con anticipación de sobra
     * para cancelar.
     */
    private static LocalDate fechaLejana;

    @BeforeAll
    static void calcularFecha() {
        // La siembra de datos crea citas de doc-1 hasta 7 días adelante: se parte de 10
        // días para no chocar con ellas (con 5 días, los lunes la fecha caía justo en el
        // día sembrado y la prueba fallaba).
        LocalDate fecha = LocalDate.now().plusDays(10);
        while (fecha.getDayOfWeek() == DayOfWeek.SATURDAY || fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
            fecha = fecha.plusDays(1);
        }
        fechaLejana = fecha;
    }

    // ---------------------------------------------------------------- utilidades

    private Respuesta enviar(String metodo, String ruta, String token, String json) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .header("Content-Type", "application/json");
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        req.method(metodo,
                json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        HttpResponse<String> r = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
        return new Respuesta(r.statusCode(), r.body());
    }

    private String login(String email, String clave) throws Exception {
        Respuesta r = enviar("POST", "/api/auth/login", null,
                "{\"email\":\"" + email + "\",\"password\":\"" + clave + "\"}");
        assertThat(r.status()).as("login de " + email).isEqualTo(200);
        return r.campo("$.token");
    }

    /**
     * Registra un paciente NUEVO y sin citas, y devuelve su token.
     */
    private String registrarPacienteNuevo() throws Exception {
        String email = "it-" + UUID.randomUUID().toString().substring(0, 8) + "@test.com";
        Respuesta registro = enviar("POST", "/api/auth/register", null,
                "{\"nombreCompleto\":\"Paciente Prueba\",\"email\":\"" + email + "\","
                        + "\"numeroIdentificacion\":\"" + System.nanoTime() + "\",\"numeroTelefonico\":\"3000000000\","
                        + "\"password\":\"123456\",\"confirmPassword\":\"123456\"}");
        assertThat(registro.status()).as("registro de " + email).isEqualTo(201);
        return login(email, "123456");
    }

    /**
     * Cada prueba usa un paciente NUEVO y sin citas. Desde el CR-05 un paciente no puede
     * tener más de 2 citas activas ni dos citas con el mismo médico el mismo día; estas
     * pruebas agendan varias citas para la misma fecha y, con un paciente compartido,
     * chocaban entre sí.
     */
    private String tokenPaciente() throws Exception {
        return registrarPacienteNuevo();
    }

    private Respuesta agendar(String token, LocalDate fecha, String hora) throws Exception {
        return enviar("POST", "/api/citas/agendar", token,
                "{\"medicoId\":\"" + MEDICO + "\",\"fecha\":\"" + fecha + "\",\"hora\":\"" + hora + "\"}");
    }

    /**
     * Cancela con un motivo de la lista (VIAJE, SALUD, TRABAJO u OTRO). {@code detalle}
     * solo se envía si no es null (CR-01).
     */
    private Respuesta cancelar(String token, Object citaId, String motivo, String detalle) throws Exception {
        String json = "{\"motivo\":\"" + motivo + "\""
                + (detalle == null ? "" : ",\"detalle\":\"" + detalle + "\"") + "}";
        return enviar("PUT", "/api/citas/" + citaId + "/cancelar", token, json);
    }

    private String agendarOk(String token, LocalDate fecha, String hora) throws Exception {
        Respuesta r = agendar(token, fecha, hora);
        assertThat(r.status()).as("agendar " + fecha + " " + hora).isEqualTo(201);
        return r.campo("$.id");
    }

    private Respuesta cambiarPlazo(String tokenAdmin, int horas) throws Exception {
        return enviar("PUT", "/api/admin/politica-cancelacion", tokenAdmin, "{\"horasMinimas\":" + horas + "}");
    }

    // ---------------------------------------------------------------- aplicación

    @Test
    void healthCheck_respondeUp() throws Exception {
        Respuesta r = enviar("GET", "/actuator/health", null, null);

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.campo("$.status")).isEqualTo("UP");
    }

    // ---------------------------------------------------------------- base de datos

    @Test
    void postgres_tieneElIndiceUnicoParcialDeFranjaActiva() {
        List<String> definiciones = jdbc.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE tablename = 'citas' AND indexname = 'uk_cita_franja_activa'",
                String.class);

        assertThat(definiciones).hasSize(1);
        assertThat(definiciones.get(0)).contains("UNIQUE").contains("CANCELADA");
    }

    @Test
    void postgres_rechazaDosCitasVigentesEnLaMismaFranja_peroPermiteReusarUnaCancelada() {
        String fecha = fechaLejana.plusDays(14).toString();
        String insertar = "INSERT INTO citas (paciente_id, medico_id, fecha, hora, estado) "
                + "VALUES (?, ?, CAST(? AS date), CAST('16:00' AS time), ?)";

        jdbc.update(insertar, "p1", MEDICO, fecha, "PENDIENTE");

        assertThatThrownBy(() -> jdbc.update(insertar, "p2", MEDICO, fecha, "CONFIRMADA"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Una cancelada no ocupa la franja, y puede haber varias
        jdbc.update(insertar, "p3", MEDICO, fecha, "CANCELADA");
        jdbc.update(insertar, "p4", MEDICO, fecha, "CANCELADA");
    }

    // ---------------------------------------------------------------- agendar y cancelar (RF6 + CR-01)

    @Test
    void cancelarConJustificacion_cambiaElEstadoYGuardaMotivoYFecha() throws Exception {
        String token = tokenPaciente();
        String id = agendarOk(token, fechaLejana, "08:00");

        Respuesta r = cancelar(token, id, "OTRO", "Viaje de trabajo");

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.campo("$.estado")).isEqualTo("CANCELADA");
        assertThat(r.campo("$.motivoCancelacion")).isEqualTo("Viaje de trabajo");

        // Lo persistido en PostgreSQL, no solo la respuesta
        assertThat(jdbc.queryForObject("SELECT estado FROM citas WHERE id = ?", String.class, Long.valueOf(id)))
                .isEqualTo("CANCELADA");
        assertThat(jdbc.queryForObject("SELECT motivo_cancelacion FROM citas WHERE id = ?", String.class,
                Long.valueOf(id)))
                .isEqualTo("Viaje de trabajo");
        assertThat(
                jdbc.queryForObject("SELECT fecha_cancelacion FROM citas WHERE id = ?", Object.class, Long.valueOf(id)))
                .isNotNull();
        assertThat(jdbc.queryForObject("SELECT tipo_motivo_cancelacion FROM citas WHERE id = ?", String.class,
                Long.valueOf(id)))
                .isEqualTo("OTRO");
    }

    @Test
    void franjaVigente_noSePuedeReservarDosVeces() throws Exception {
        String token = tokenPaciente();
        agendarOk(token, fechaLejana, "08:30");

        Respuesta repetida = agendar(token, fechaLejana, "08:30");

        assertThat(repetida.status()).isEqualTo(409);
    }

    @Test
    void franjaDeUnaCitaCancelada_sePuedeReservarDeNuevo() throws Exception {
        String token = tokenPaciente();
        String id = agendarOk(token, fechaLejana, "09:00");
        assertThat(cancelar(token, id, "VIAJE", null).status()).isEqualTo(200);

        Respuesta nueva = agendar(token, fechaLejana, "09:00");

        assertThat(nueva.status()).isEqualTo(201);
        assertThat(nueva.campo("$.id")).isNotEqualTo(id);
    }

    @Test
    void cancelarConMotivoOtroSinEscribirlo_devuelve400() throws Exception {
        String token = tokenPaciente();
        String id = agendarOk(token, fechaLejana, "09:30");

        assertThat(cancelar(token, id, "OTRO", "").status()).isEqualTo(400);
        assertThat(jdbc.queryForObject("SELECT estado FROM citas WHERE id = ?", String.class, Long.valueOf(id)))
                .as("la cita no debe cambiar").isEqualTo("PENDIENTE");
    }

    @Test
    void cancelarUnaCitaYaCancelada_devuelve400() throws Exception {
        String token = tokenPaciente();
        String id = agendarOk(token, fechaLejana, "10:00");
        assertThat(cancelar(token, id, "SALUD", null).status()).isEqualTo(200);

        assertThat(cancelar(token, id, "SALUD", null).status()).isEqualTo(400);
    }

    @Test
    void cancelarConMenosDelPlazoVigente_devuelve400ConElPlazoEnElMensaje() throws Exception {
        LocalDate manana = LocalDate.now().plusDays(1);
        assumeTrue(manana.getDayOfWeek() != DayOfWeek.SATURDAY && manana.getDayOfWeek() != DayOfWeek.SUNDAY,
                "mañana no es día hábil: no se puede agendar para probar la regla");
        String token = tokenPaciente();
        String id = agendarOk(token, manana, "11:00");

        Respuesta r = cancelar(token, id, "TRABAJO", null);

        assertThat(r.status()).isEqualTo(400);
        assertThat(r.campo("$.message")).contains("48 horas");
    }

    // ---------------------------------------------------------------- autorización

    @Test
    void cancelarLaCitaDeOtroPaciente_devuelve403() throws Exception {
        String dueno = tokenPaciente();
        String id = agendarOk(dueno, fechaLejana, "10:30");

        String otroPaciente = registrarPacienteNuevo();

        assertThat(cancelar(otroPaciente, id, "VIAJE", null).status()).isEqualTo(403);
    }

    @Test
    void listadoYExportacionDeCitas_exigenSesionYRolDePersonal() throws Exception {
        String exportar = "/api/citas/exportar-agendador?medicoId=" + MEDICO + "&fecha=" + fechaLejana;

        // Sin token: antes de este control cualquiera podia leer todas las citas y los
        // datos de los pacientes
        assertThat(enviar("GET", "/api/citas", null, null).status()).isEqualTo(401);
        assertThat(enviar("GET", exportar, null, null).status()).isEqualTo(401);

        // Con sesion de paciente: no es personal de la clinica
        String paciente = tokenPaciente();
        assertThat(enviar("GET", "/api/citas", paciente, null).status()).isEqualTo(403);
        assertThat(enviar("GET", exportar, paciente, null).status()).isEqualTo(403);
    }

    @Test
    void soloUnPacientePuedeCancelar_elAdminRecibe403() throws Exception {
        String id = agendarOk(tokenPaciente(), fechaLejana, "11:30");

        assertThat(cancelar(login(ADMIN_EMAIL, ADMIN_CLAVE), id, "VIAJE", null).status()).isEqualTo(403);
    }

    @Test
    void cancelarSinToken_devuelve401() throws Exception {
        assertThat(cancelar(null, 1, "VIAJE", null).status()).isEqualTo(401);
    }

    @Test
    void cancelarUnaCitaQueNoExiste_devuelve404() throws Exception {
        assertThat(cancelar(tokenPaciente(), 987654321L, "VIAJE", null).status()).isEqualTo(404);
    }

    // ---------------------------------------------------------------- CR-01: plazo de cancelación configurable

    @Test
    void pacienteConsultaLaPolitica_recibePlazoPorDefectoYLaListaDeMotivos() throws Exception {
        Respuesta r = enviar("GET", "/api/citas/politica-cancelacion", tokenPaciente(), null);

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.campo("$.horasMinimas")).isEqualTo("48");
        assertThat(r.campo("$.motivos.length()")).isEqualTo("4");
        assertThat(r.campo("$.motivos[3].codigo")).isEqualTo("OTRO");
        assertThat(r.campo("$.motivos[3].requiereDetalle")).isEqualTo("true");
    }

    @Test
    void elAdminCambiaElPlazo_yLaNuevaReglaAplicaDeInmediato() throws Exception {
        String admin = login(ADMIN_EMAIL, ADMIN_CLAVE);
        String paciente = registrarPacienteNuevo();
        String id = agendarOk(paciente, fechaLejana, "14:00");
        try {
            // La cita está a unos 10 días: con un plazo de 720 h (30 días) ya no se puede cancelar
            assertThat(cambiarPlazo(admin, 720).status()).isEqualTo(200);
            Respuesta rechazada = cancelar(paciente, id, "VIAJE", null);
            assertThat(rechazada.status()).isEqualTo(400);
            assertThat(rechazada.campo("$.message")).contains("720 horas");

            // El admin baja el plazo a 24 h y, sin reiniciar ni desplegar, la MISMA cita ya se puede cancelar
            assertThat(cambiarPlazo(admin, 24).status()).isEqualTo(200);
            assertThat(cancelar(paciente, id, "VIAJE", null).status()).isEqualTo(200);
        } finally {
            cambiarPlazo(admin, 48);
        }
    }

    @Test
    void unPacienteNoPuedeCambiarElPlazo_recibe403() throws Exception {
        assertThat(cambiarPlazo(tokenPaciente(), 1).status()).isEqualTo(403);
    }
}