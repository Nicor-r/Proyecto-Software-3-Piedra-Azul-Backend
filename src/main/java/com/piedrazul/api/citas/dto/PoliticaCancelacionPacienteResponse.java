package com.piedrazul.api.citas.dto;

import java.util.List;

/**
 * Política de cancelación vigente para el paciente (CR-01): el plazo en horas que
 * configuró el administrador y la lista de motivos que puede elegir.
 */
public record PoliticaCancelacionPacienteResponse(int horasMinimas, List<MotivoCancelacionDTO> motivos) {
}