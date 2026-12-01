package com.piedrazul.api.scheduling.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.piedrazul.api.scheduling.domain.PlazoCancelacion;
import com.piedrazul.api.scheduling.dto.ErrorResponse;
import com.piedrazul.api.scheduling.dto.PoliticaCancelacionRequest;
import com.piedrazul.api.scheduling.dto.PoliticaCancelacionResponse;
import com.piedrazul.api.scheduling.exception.SchedulingException;
import com.piedrazul.api.scheduling.service.PoliticaCancelacionService;

/**
 * @file PoliticaCancelacionController.java
 * @brief Endpoints del administrador para la política de cancelación (CR-01).
 *
 * @details
 * - {@code GET /api/admin/politica-cancelacion}: plazo vigente.
 * - {@code PUT /api/admin/politica-cancelacion}: cambia el plazo; aplica de inmediato.
 *
 * Solo el rol ADMIN puede usarlos (lo valida {@code SchedulingAuthorizationInterceptor}).
 */
@RestController
@RequestMapping("/api/admin/politica-cancelacion")
public class PoliticaCancelacionController {

    private final PoliticaCancelacionService politicaCancelacionService;

    public PoliticaCancelacionController(PoliticaCancelacionService politicaCancelacionService) {
        this.politicaCancelacionService = politicaCancelacionService;
    }

    @GetMapping
    public ResponseEntity<PoliticaCancelacionResponse> obtener() {
        return ResponseEntity.ok(aRespuesta(politicaCancelacionService.obtenerPlazoVigente()));
    }

    @PutMapping
    public ResponseEntity<PoliticaCancelacionResponse> actualizar(
            @RequestBody PoliticaCancelacionRequest request) {
        PlazoCancelacion guardado = politicaCancelacionService.actualizarPlazo(request.getHorasMinimas());
        return ResponseEntity.ok(aRespuesta(guardado));
    }

    @ExceptionHandler(SchedulingException.class)
    public ResponseEntity<ErrorResponse> handleSchedulingException(SchedulingException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(ex.getMessage()));
    }

    private PoliticaCancelacionResponse aRespuesta(PlazoCancelacion plazo) {
        return new PoliticaCancelacionResponse(plazo.getHoras());
    }
}