package com.piedrazul.api.citas.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.server.ResponseStatusException;

import com.piedrazul.api.iam.domain.RoleEnum;
import com.piedrazul.api.iam.domain.User;
import com.piedrazul.api.iam.provider.TokenProvider;
import com.piedrazul.api.iam.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CitasAuthorizationInterceptorTest {

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CitasAuthorizationInterceptor interceptor;

    @Test
    void preHandle_sugerenciasConTokenTerapista_permiteAcceso() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/citas/pacientes/sugerencias");
        request.addHeader("Authorization", "Bearer terapista-token");
        when(tokenProvider.validateToken("terapista-token")).thenReturn(true);
        when(tokenProvider.getRoleFromToken("terapista-token")).thenReturn(RoleEnum.THERAPIST);

        boolean allowed = interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

        assertThat(allowed).isTrue();
    }

    @Test
    void preHandle_sugerenciasConTokensMedicoAdminAgendador_permiteAcceso() {
        for (RoleEnum rol : new RoleEnum[] { RoleEnum.MEDICO, RoleEnum.ADMIN, RoleEnum.AGENDADOR }) {
            String token = "token-" + rol.name();
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/citas/pacientes/sugerencias");
            request.addHeader("Authorization", "Bearer " + token);
            when(tokenProvider.validateToken(token)).thenReturn(true);
            when(tokenProvider.getRoleFromToken(token)).thenReturn(rol);

            boolean allowed = interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

            assertThat(allowed).isTrue();
        }
    }

    @Test
    void preHandle_sugerenciasConTokenPaciente_retornaForbidden() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/citas/pacientes/sugerencias");
        request.addHeader("Authorization", "Bearer paciente-token");
        when(tokenProvider.validateToken("paciente-token")).thenReturn(true);
        when(tokenProvider.getRoleFromToken("paciente-token")).thenReturn(RoleEnum.PATIENT);

        assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode")
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    private void assertAccesoPermitido(String ruta, RoleEnum rol) {
        String token = "token-" + rol.name();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", ruta);
        request.addHeader("Authorization", "Bearer " + token);
        when(tokenProvider.validateToken(token)).thenReturn(true);
        when(tokenProvider.getRoleFromToken(token)).thenReturn(rol);

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), new Object())).isTrue();
    }

    private void assertAccesoDenegado(String ruta, RoleEnum rol, HttpStatus esperado) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", ruta);
        if (rol != null) {
            String token = "token-" + rol.name();
            request.addHeader("Authorization", "Bearer " + token);
            when(tokenProvider.validateToken(token)).thenReturn(true);
            when(tokenProvider.getRoleFromToken(token)).thenReturn(rol);
        }

        assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode")
                .isEqualTo(esperado);
    }

    @Test
    void preHandle_listadoDeCitasSinToken_retornaUnauthorized() {
        assertAccesoDenegado("/api/citas", null, HttpStatus.UNAUTHORIZED);
        assertAccesoDenegado("/api/citas/exportar-agendador", null, HttpStatus.UNAUTHORIZED);
    }

    @Test
    void preHandle_listadoDeCitasConAgendadorOAdmin_permiteAcceso() {
        for (String ruta : new String[] { "/api/citas", "/api/citas/exportar-agendador" }) {
            assertAccesoPermitido(ruta, RoleEnum.AGENDADOR);
            assertAccesoPermitido(ruta, RoleEnum.ADMIN);
        }
    }

    @Test
    void preHandle_listadoDeCitasConPacienteMedicoOTerapista_retornaForbidden() {
        for (String ruta : new String[] { "/api/citas", "/api/citas/exportar-agendador" }) {
            assertAccesoDenegado(ruta, RoleEnum.PATIENT, HttpStatus.FORBIDDEN);
            assertAccesoDenegado(ruta, RoleEnum.MEDICO, HttpStatus.FORBIDDEN);
            assertAccesoDenegado(ruta, RoleEnum.THERAPIST, HttpStatus.FORBIDDEN);
        }
    }

    @Test
    void preHandle_exportarDelTerapistaSigueFuncionandoParaTerapista() {
        assertAccesoPermitido("/api/citas/exportar", RoleEnum.THERAPIST);
        assertAccesoDenegado("/api/citas/exportar", RoleEnum.AGENDADOR, HttpStatus.FORBIDDEN);
    }

    @Test
    void preHandle_sinToken_retornaUnauthorized() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/citas/pacientes/sugerencias");

        assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode")
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void preHandle_preflightOptions_permiteAcceso() {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/citas/pacientes/sugerencias");

        boolean allowed = interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

        assertThat(allowed).isTrue();
    }

    @Test
    void preHandle_cancelarConTokenPaciente_permiteAcceso() {
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/citas/7/cancelar");
        request.addHeader("Authorization", "Bearer paciente-token");
        when(tokenProvider.validateToken("paciente-token")).thenReturn(true);
        when(tokenProvider.getRoleFromToken("paciente-token")).thenReturn(RoleEnum.PATIENT);

        boolean allowed = interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

        assertThat(allowed).isTrue();
    }

    @Test
    void preHandle_cancelarConOtrosRoles_retornaForbidden() {
        for (RoleEnum rol : new RoleEnum[] { RoleEnum.ADMIN, RoleEnum.AGENDADOR, RoleEnum.MEDICO, RoleEnum.THERAPIST }) {
            String token = "token-" + rol.name();
            MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/citas/7/cancelar");
            request.addHeader("Authorization", "Bearer " + token);
            when(tokenProvider.validateToken(token)).thenReturn(true);
            when(tokenProvider.getRoleFromToken(token)).thenReturn(rol);

            assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                    .isInstanceOf(ResponseStatusException.class)
                    .extracting("statusCode")
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
    }

    @Test
    void preHandle_cancelarSinToken_retornaUnauthorized() {
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/citas/7/cancelar");

        assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode")
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ---- Autorizacion: agendar, mis citas y franjas son solo del paciente ----

    private void assertMetodoDenegado(String metodo, String ruta, RoleEnum rol) {
        String token = "token-" + rol.name();
        MockHttpServletRequest request = new MockHttpServletRequest(metodo, ruta);
        request.addHeader("Authorization", "Bearer " + token);
        when(tokenProvider.validateToken(token)).thenReturn(true);
        when(tokenProvider.getRoleFromToken(token)).thenReturn(rol);

        assertThatThrownBy(() -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode")
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void preHandle_agendarMisCitasYFranjasConPaciente_permiteAcceso() {
        assertAccesoPermitido("/api/citas/agendar", RoleEnum.PATIENT);
        assertAccesoPermitido("/api/citas/mis-citas", RoleEnum.PATIENT);
        assertAccesoPermitido("/api/citas/disponibles", RoleEnum.PATIENT);
    }

    @Test
    void preHandle_agendarMisCitasYFranjasConOtrosRoles_retornaForbidden() {
        for (RoleEnum rol : new RoleEnum[] { RoleEnum.ADMIN, RoleEnum.AGENDADOR, RoleEnum.MEDICO, RoleEnum.THERAPIST }) {
            assertMetodoDenegado("POST", "/api/citas/agendar", rol);
            assertMetodoDenegado("GET", "/api/citas/mis-citas", rol);
            assertMetodoDenegado("GET", "/api/citas/disponibles", rol);
        }
    }

    @Test
    void preHandle_agendarSinToken_retornaUnauthorized() {
        assertAccesoDenegado("/api/citas/agendar", null, HttpStatus.UNAUTHORIZED);
    }

    // ---- Autorizacion: un paciente solo ve su propio historial ----

    private void pacienteConCedula(String cedula) {
        User usuario = mock(User.class);
        when(usuario.getNumeroIdentificacion()).thenReturn(cedula);
        when(tokenProvider.getEmailFromToken("token-PATIENT")).thenReturn("paciente@piedrazul.com");
        when(userRepository.findByEmail("paciente@piedrazul.com")).thenReturn(Optional.of(usuario));
    }

    @Test
    void preHandle_historialPropioConPaciente_permiteAcceso() {
        pacienteConCedula("1061000099");
        assertAccesoPermitido("/api/citas/paciente/1061000099", RoleEnum.PATIENT);
    }

    @Test
    void preHandle_historialDeOtroPacienteConPaciente_retornaForbidden() {
        pacienteConCedula("1061000099");
        assertAccesoDenegado("/api/citas/paciente/1061000001", RoleEnum.PATIENT, HttpStatus.FORBIDDEN);
    }

    @Test
    void preHandle_historialConPacienteSinPerfil_retornaForbidden() {
        when(tokenProvider.getEmailFromToken("token-PATIENT")).thenReturn("fantasma@piedrazul.com");
        when(userRepository.findByEmail("fantasma@piedrazul.com")).thenReturn(Optional.empty());
        assertAccesoDenegado("/api/citas/paciente/1061000001", RoleEnum.PATIENT, HttpStatus.FORBIDDEN);
    }

    @Test
    void preHandle_historialDeCualquierPacienteConPersonal_permiteAcceso() {
        assertAccesoPermitido("/api/citas/paciente/1061000001", RoleEnum.AGENDADOR);
        assertAccesoPermitido("/api/citas/paciente/1061000001", RoleEnum.ADMIN);
        assertAccesoPermitido("/api/citas/paciente/1061000001", RoleEnum.THERAPIST);
    }
}
