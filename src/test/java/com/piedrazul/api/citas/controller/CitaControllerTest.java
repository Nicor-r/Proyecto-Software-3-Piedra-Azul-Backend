package com.piedrazul.api.citas.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.piedrazul.api.citas.domain.EstadoCita;
import com.piedrazul.api.citas.dto.AgendarCitaRequest;
import com.piedrazul.api.citas.dto.CitaDTO;
import com.piedrazul.api.citas.dto.PacienteSugerenciaDTO;
import com.piedrazul.api.citas.exception.GlobalExceptionHandler;
import com.piedrazul.api.citas.exception.ReglaAgendamientoException;
import com.piedrazul.api.citas.security.AuthenticatedUser;
import com.piedrazul.api.citas.service.CitaCsvExporter;
import com.piedrazul.api.citas.service.CitaService;
import com.piedrazul.api.citas.service.SugerenciaPacientesService;
import com.piedrazul.api.iam.infrastructure.repository.SpringDataTerapistaRepository;
import com.piedrazul.api.iam.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CitaControllerTest {

    private static final String PACIENTE_EMAIL = "paciente@test.com";

    @Mock
    private CitaService citaService;

    @Mock
    private CitaCsvExporter csvExporter;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SpringDataTerapistaRepository terapistaRepository;

    @Mock
    private SugerenciaPacientesService sugerenciaPacientesService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        CitaController controller = new CitaController(
                citaService, csvExporter, userRepository, terapistaRepository, sugerenciaPacientesService);
        HandlerMethodArgumentResolver usuarioFijo = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticatedUser.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mav,
                    NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                return PACIENTE_EMAIL;
            }
        };
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(usuarioFijo)
                .build();
    }

    @Test
    void sugerirPacientes_conPrefijoValido_retorna200ConListaSugerencias() throws Exception {
        when(sugerenciaPacientesService.sugerirPorCedula("106")).thenReturn(List.of(
                new PacienteSugerenciaDTO("1061000001", "Ana Ruiz"),
                new PacienteSugerenciaDTO("1061000002", "Marta Gómez")));

        mockMvc.perform(get("/api/citas/pacientes/sugerencias").param("cedula", "106"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].cedula").value("1061000001"))
                .andExpect(jsonPath("$[0].nombreCompleto").value("Ana Ruiz"));
    }

    @Test
    void sugerirPacientes_sinParametroCedula_retorna200ConListaVacia() throws Exception {
        when(sugerenciaPacientesService.sugerirPorCedula(null)).thenReturn(List.of());

        mockMvc.perform(get("/api/citas/pacientes/sugerencias"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void agendarCita_comoPaciente_retorna201Created() throws Exception {
        LocalDate fecha = LocalDate.now().plusDays(3);
        CitaDTO dto = new CitaDTO(15L, PACIENTE_EMAIL, "doc-1", fecha, LocalTime.of(9, 0), EstadoCita.PENDIENTE);
        when(citaService.agendarCita(any(AgendarCitaRequest.class), eq(PACIENTE_EMAIL)))
                .thenReturn(dto);

        mockMvc.perform(post("/api/citas/agendar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medicoId\":\"doc-1\",\"fecha\":\"" + fecha + "\",\"hora\":\"09:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(15))
                .andExpect(jsonPath("$.pacienteId").value(PACIENTE_EMAIL));
    }

    @Test
    void agendarCita_cuandoSuperaLimiteCR05_retorna409Conflict() throws Exception {
        LocalDate fecha = LocalDate.now().plusDays(3);
        when(citaService.agendarCita(any(AgendarCitaRequest.class), eq(PACIENTE_EMAIL)))
                .thenThrow(new ReglaAgendamientoException("El paciente ya tiene el límite de 2 citas activas permitidas"));

        mockMvc.perform(post("/api/citas/agendar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medicoId\":\"doc-1\",\"fecha\":\"" + fecha + "\",\"hora\":\"09:00\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("El paciente ya tiene el límite de 2 citas activas permitidas"));
    }
}
