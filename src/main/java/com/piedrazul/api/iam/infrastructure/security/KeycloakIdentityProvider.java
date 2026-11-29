package com.piedrazul.api.iam.infrastructure.security;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.piedrazul.api.iam.domain.RoleEnum;
import com.piedrazul.api.iam.exception.AuthException;
import com.piedrazul.api.iam.exception.IdentityProviderException;
import com.piedrazul.api.iam.provider.IdentityProvider;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Implementacion de IdentityProvider sobre la API de administracion de Keycloak.
 * El backend se autentica con su propia cuenta de servicio (cliente
 * piedrazul-backend, grant client_credentials), que solo tiene permiso para
 * gestionar usuarios del realm.
 */
@Component
public class KeycloakIdentityProvider implements IdentityProvider {

    private static final Logger log = LoggerFactory.getLogger(KeycloakIdentityProvider.class);

    // Keycloak en el plan gratuito puede tardar un par de minutos en despertar.
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(90);
    private static final Duration TOKEN_SAFETY_MARGIN = Duration.ofSeconds(30);

    private final String adminUrl;
    private final String realm;
    private final String clientId;
    private final String clientSecret;
    private final HttpClient httpClient;
    private final ObjectMapper mapper = JsonMapper.builder().build();

    private String cachedToken;
    private Instant cachedTokenExpiry = Instant.EPOCH;

    @Autowired
    public KeycloakIdentityProvider(
            @Value("${app.keycloak.admin-url}") String adminUrl,
            @Value("${app.keycloak.realm}") String realm,
            @Value("${app.keycloak.admin-client-id}") String clientId,
            @Value("${app.keycloak.admin-client-secret}") String clientSecret) {
        this(adminUrl, realm, clientId, clientSecret,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
    }

    public KeycloakIdentityProvider(String adminUrl, String realm, String clientId,
                                    String clientSecret, HttpClient httpClient) {
        this.adminUrl = adminUrl.endsWith("/") ? adminUrl.substring(0, adminUrl.length() - 1) : adminUrl;
        this.realm = realm;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.httpClient = httpClient;
    }

    @Override
    public String createUser(String email, String nombreCompleto, String password, RoleEnum role) {
        String token = adminToken();
        String[] partes = dividirNombre(nombreCompleto);

        Map<String, Object> cuerpo = Map.of(
                "username", email,
                "email", email,
                "firstName", partes[0],
                "lastName", partes[1],
                "enabled", true,
                "emailVerified", true,
                "credentials", List.of(Map.of("type", "password", "value", password, "temporary", false)));

        HttpResponse<String> respuesta = enviar(HttpRequest.newBuilder()
                .uri(adminUri("/users"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(escribirJson(cuerpo))));

        if (respuesta.statusCode() == 409) {
            throw new AuthException("El correo ya se encuentra registrado");
        }
        if (respuesta.statusCode() == 400) {
            throw new AuthException("No se pudo crear la cuenta: revisa los datos y la contrasena");
        }
        if (respuesta.statusCode() != 201) {
            throw new IdentityProviderException("Keycloak respondio " + respuesta.statusCode() + " al crear el usuario");
        }

        String userId = idDesdeLocation(respuesta);
        try {
            asignarRol(token, userId, role);
        } catch (RuntimeException e) {
            deleteUser(userId);
            throw e;
        }
        return userId;
    }

    @Override
    public void deleteUser(String userId) {
        try {
            enviar(HttpRequest.newBuilder()
                    .uri(adminUri("/users/" + userId))
                    .header("Authorization", "Bearer " + adminToken())
                    .DELETE());
        } catch (RuntimeException e) {
            log.warn("No se pudo deshacer la creacion del usuario {} en Keycloak", userId, e);
        }
    }

    private void asignarRol(String token, String userId, RoleEnum role) {
        HttpResponse<String> rol = enviar(HttpRequest.newBuilder()
                .uri(adminUri("/roles/" + role.name()))
                .header("Authorization", "Bearer " + token)
                .GET());
        if (rol.statusCode() != 200) {
            throw new IdentityProviderException("El rol " + role.name() + " no existe en Keycloak");
        }

        HttpResponse<String> asignacion = enviar(HttpRequest.newBuilder()
                .uri(adminUri("/users/" + userId + "/role-mappings/realm"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("[" + rol.body() + "]")));
        if (asignacion.statusCode() != 204) {
            throw new IdentityProviderException("Keycloak respondio " + asignacion.statusCode() + " al asignar el rol");
        }
    }

    /** Token de la cuenta de servicio, reutilizado hasta poco antes de su expiracion. */
    private synchronized String adminToken() {
        if (cachedToken != null && Instant.now().isBefore(cachedTokenExpiry)) {
            return cachedToken;
        }
        if (clientSecret == null || clientSecret.isBlank()) {
            throw new IdentityProviderException("Keycloak no esta configurado: falta el secreto del cliente del backend");
        }

        String formulario = "grant_type=client_credentials"
                + "&client_id=" + codificar(clientId)
                + "&client_secret=" + codificar(clientSecret);

        HttpResponse<String> respuesta = enviar(HttpRequest.newBuilder()
                .uri(URI.create(adminUrl + "/realms/" + realm + "/protocol/openid-connect/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulario)));

        if (respuesta.statusCode() != 200) {
            throw new IdentityProviderException("Keycloak rechazo las credenciales del backend (" + respuesta.statusCode() + ")");
        }
        try {
            JsonNode json = mapper.readTree(respuesta.body());
            cachedToken = json.get("access_token").asText();
            cachedTokenExpiry = Instant.now()
                    .plusSeconds(json.path("expires_in").asLong(60))
                    .minus(TOKEN_SAFETY_MARGIN);
            return cachedToken;
        } catch (JacksonException | NullPointerException e) {
            throw new IdentityProviderException("Respuesta de token de Keycloak no valida", e);
        }
    }

    private HttpResponse<String> enviar(HttpRequest.Builder builder) {
        try {
            return httpClient.send(builder.timeout(REQUEST_TIMEOUT).build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IdentityProviderException("No se pudo conectar con Keycloak", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IdentityProviderException("Conexion con Keycloak interrumpida", e);
        }
    }

    private URI adminUri(String ruta) {
        return URI.create(adminUrl + "/admin/realms/" + realm + ruta);
    }

    private String escribirJson(Object valor) {
        try {
            return mapper.writeValueAsString(valor);
        } catch (JacksonException e) {
            throw new IdentityProviderException("No se pudo preparar la solicitud a Keycloak", e);
        }
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    private static String idDesdeLocation(HttpResponse<String> respuesta) {
        String location = respuesta.headers().firstValue("Location")
                .orElseThrow(() -> new IdentityProviderException("Keycloak no devolvio el identificador del usuario"));
        return location.substring(location.lastIndexOf('/') + 1);
    }

    /** Keycloak exige nombre y apellido: primera palabra y el resto (o el mismo nombre si hay una sola). */
    static String[] dividirNombre(String nombreCompleto) {
        String limpio = nombreCompleto == null ? "" : nombreCompleto.trim().replaceAll("\\s+", " ");
        if (limpio.isEmpty()) {
            return new String[] {"-", "-"};
        }
        int espacio = limpio.indexOf(' ');
        if (espacio < 0) {
            return new String[] {limpio, limpio};
        }
        return new String[] {limpio.substring(0, espacio), limpio.substring(espacio + 1)};
    }
}
