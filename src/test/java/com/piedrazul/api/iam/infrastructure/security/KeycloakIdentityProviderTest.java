package com.piedrazul.api.iam.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.piedrazul.api.iam.domain.RoleEnum;
import com.piedrazul.api.iam.exception.AuthException;
import com.piedrazul.api.iam.exception.IdentityProviderException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/** Prueba KeycloakIdentityProvider contra un Keycloak simulado en un servidor HTTP local. */
class KeycloakIdentityProviderTest {

    private HttpServer servidor;
    private String baseUrl;
    private final List<String> peticiones = new ArrayList<>();
    private final List<String> cuerpos = new ArrayList<>();
    private final List<String> autorizaciones = new ArrayList<>();

    private int estadoCrearUsuario;
    private int estadoRol;
    private int estadoAsignarRol;

    @BeforeEach
    void setUp() throws IOException {
        estadoCrearUsuario = 201;
        estadoRol = 200;
        estadoAsignarRol = 204;

        servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servidor.createContext("/", this::atender);
        servidor.start();
        baseUrl = "http://localhost:" + servidor.getAddress().getPort();
    }

    @AfterEach
    void tearDown() {
        servidor.stop(0);
    }

    private void atender(HttpExchange e) throws IOException {
        String ruta = e.getRequestURI().getPath();
        String metodo = e.getRequestMethod();
        peticiones.add(metodo + " " + ruta);
        cuerpos.add(new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        autorizaciones.add(e.getRequestHeaders().getFirst("Authorization"));

        int estado;
        String respuesta = "";
        if (ruta.endsWith("/protocol/openid-connect/token")) {
            estado = 200;
            respuesta = "{\"access_token\":\"token-servicio\",\"expires_in\":300}";
        } else if (ruta.equals("/admin/realms/piedrazul/users") && metodo.equals("POST")) {
            estado = estadoCrearUsuario;
            if (estado == 201) {
                e.getResponseHeaders().add("Location", baseUrl + "/admin/realms/piedrazul/users/id-nuevo");
            }
        } else if (ruta.startsWith("/admin/realms/piedrazul/roles/")) {
            estado = estadoRol;
            respuesta = "{\"id\":\"r1\",\"name\":\"PATIENT\"}";
        } else if (ruta.endsWith("/role-mappings/realm")) {
            estado = estadoAsignarRol;
        } else if (metodo.equals("DELETE")) {
            estado = 204;
        } else {
            estado = 404;
        }

        byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
        e.sendResponseHeaders(estado, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            e.getResponseBody().write(bytes);
        }
        e.close();
    }

    private KeycloakIdentityProvider proveedor(String secreto) {
        return new KeycloakIdentityProvider(baseUrl, "piedrazul", "piedrazul-backend", secreto,
                HttpClient.newHttpClient());
    }

    @Test
    void createUser_creaElUsuarioConSuContrasenaYLeAsignaElRol() {
        String id = proveedor("secreto").createUser("ana@test.com", "Ana María Torres", "Clave123*", RoleEnum.PATIENT);

        assertThat(id).isEqualTo("id-nuevo");
        assertThat(peticiones).containsExactly(
                "POST /realms/piedrazul/protocol/openid-connect/token",
                "POST /admin/realms/piedrazul/users",
                "GET /admin/realms/piedrazul/roles/PATIENT",
                "POST /admin/realms/piedrazul/users/id-nuevo/role-mappings/realm");

        String cuerpoUsuario = cuerpos.get(1);
        assertThat(cuerpoUsuario)
                .contains("\"email\":\"ana@test.com\"")
                .contains("\"firstName\":\"Ana\"")
                .contains("\"lastName\":\"María Torres\"")
                .contains("\"value\":\"Clave123*\"")
                .contains("\"temporary\":false");
        assertThat(autorizaciones.get(1)).isEqualTo("Bearer token-servicio");
        assertThat(cuerpos.get(3)).isEqualTo("[{\"id\":\"r1\",\"name\":\"PATIENT\"}]");
    }

    @Test
    void createUser_reutilizaElTokenDeServicioEntreLlamadas() {
        KeycloakIdentityProvider kc = proveedor("secreto");

        kc.createUser("a@test.com", "Ana Uno", "Clave123*", RoleEnum.PATIENT);
        kc.createUser("b@test.com", "Beto Dos", "Clave123*", RoleEnum.PATIENT);

        long pedidosDeToken = peticiones.stream().filter(p -> p.endsWith("/protocol/openid-connect/token")).count();
        assertThat(pedidosDeToken).isEqualTo(1);
    }

    @Test
    void createUser_correoYaExistente_lanzaAuthException() {
        estadoCrearUsuario = 409;

        assertThatThrownBy(() -> proveedor("secreto").createUser("ana@test.com", "Ana Torres", "Clave123*", RoleEnum.PATIENT))
                .isInstanceOf(AuthException.class)
                .hasMessage("El correo ya se encuentra registrado");
    }

    @Test
    void createUser_datosRechazados_lanzaAuthException() {
        estadoCrearUsuario = 400;

        assertThatThrownBy(() -> proveedor("secreto").createUser("ana@test.com", "Ana Torres", "x", RoleEnum.PATIENT))
                .isInstanceOf(AuthException.class);
    }

    @Test
    void createUser_siFallaElRol_eliminaElUsuarioCreado() {
        estadoRol = 404;

        assertThatThrownBy(() -> proveedor("secreto").createUser("ana@test.com", "Ana Torres", "Clave123*", RoleEnum.PATIENT))
                .isInstanceOf(IdentityProviderException.class);

        assertThat(peticiones).contains("DELETE /admin/realms/piedrazul/users/id-nuevo");
    }

    @Test
    void createUser_sinSecretoConfigurado_lanzaIdentityProviderException() {
        assertThatThrownBy(() -> proveedor("").createUser("ana@test.com", "Ana Torres", "Clave123*", RoleEnum.PATIENT))
                .isInstanceOf(IdentityProviderException.class);
        assertThat(peticiones).isEmpty();
    }

    @Test
    void createUser_keycloakCaido_lanzaIdentityProviderException() {
        servidor.stop(0);

        assertThatThrownBy(() -> proveedor("secreto").createUser("ana@test.com", "Ana Torres", "Clave123*", RoleEnum.PATIENT))
                .isInstanceOf(IdentityProviderException.class);
    }

    @Test
    void deleteUser_nuncaLanzaExcepcionAunqueKeycloakEsteCaido() {
        servidor.stop(0);

        proveedor("secreto").deleteUser("id-cualquiera");
    }

    @Test
    void dividirNombre_separaNombreYApellido() {
        assertThat(KeycloakIdentityProvider.dividirNombre("Ana María Torres")).containsExactly("Ana", "María Torres");
        assertThat(KeycloakIdentityProvider.dividirNombre("  Luis   Pérez ")).containsExactly("Luis", "Pérez");
        assertThat(KeycloakIdentityProvider.dividirNombre("Madonna")).containsExactly("Madonna", "Madonna");
        assertThat(KeycloakIdentityProvider.dividirNombre("")).containsExactly("-", "-");
    }
}
