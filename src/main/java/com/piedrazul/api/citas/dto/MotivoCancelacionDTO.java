package com.piedrazul.api.citas.dto;

/**
 * Una opción de motivo de cancelación tal como la ve el frontend (CR-01).
 * Ej.: { "codigo": "OTRO", "etiqueta": "Otro", "requiereDetalle": true }
 */
public record MotivoCancelacionDTO(String codigo, String etiqueta, boolean requiereDetalle) {
}