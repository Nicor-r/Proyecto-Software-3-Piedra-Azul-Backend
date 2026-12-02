package com.piedrazul.api.citas.controller;

import java.util.Arrays;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.piedrazul.api.citas.domain.MotivoCancelacion;
import com.piedrazul.api.citas.dto.MotivoCancelacionDTO;
import com.piedrazul.api.citas.dto.PoliticaCancelacionPacienteResponse;
import com.piedrazul.api.scheduling.service.PoliticaCancelacionService;

/**
 * {@code GET /api/citas/politica-cancelacion} (CR-01): le dice al paciente con cuántas
 * horas de anticipación puede cancelar hoy y qué motivos puede elegir. Así el frontend
 * no tiene el plazo ni la lista quemados.
 */
@RestController
@RequestMapping("/api/citas/politica-cancelacion")
public class PoliticaCancelacionPacienteController {

    private final PoliticaCancelacionService politicaCancelacionService;

    public PoliticaCancelacionPacienteController(PoliticaCancelacionService politicaCancelacionService) {
        this.politicaCancelacionService = politicaCancelacionService;
    }

    @GetMapping
    public ResponseEntity<PoliticaCancelacionPacienteResponse> obtener() {
        List<MotivoCancelacionDTO> motivos = Arrays.stream(MotivoCancelacion.values())
                .map(m -> new MotivoCancelacionDTO(m.name(), m.getEtiqueta(), m.requiereDetalle()))
                .toList();
        int horas = politicaCancelacionService.obtenerPlazoVigente().getHoras();
        return ResponseEntity.ok(new PoliticaCancelacionPacienteResponse(horas, motivos));
    }
}