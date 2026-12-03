package com.piedrazul.api.citas.security;

import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import com.piedrazul.api.iam.domain.RoleEnum;
import com.piedrazul.api.iam.provider.TokenProvider;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class CitasAuthorizationInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private static final Set<RoleEnum> AGENDAR_ROLES =
        Set.of(RoleEnum.PATIENT);

    private static final Set<RoleEnum> EXPORT_ROLES =
        Set.of(RoleEnum.THERAPIST, RoleEnum.ADMIN);

    /** Listado de todas las citas y su exportacion para el agendador: solo personal administrativo. */
    private static final Set<RoleEnum> LISTADO_ROLES =
        Set.of(RoleEnum.AGENDADOR, RoleEnum.ADMIN);
    private static final Set<RoleEnum> HISTORIAL_ROLES =
        Set.of(RoleEnum.THERAPIST, RoleEnum.ADMIN, RoleEnum.PATIENT, RoleEnum.AGENDADOR);

    private static final Set<RoleEnum> SUGERENCIAS_ROLES =
        Set.of(RoleEnum.THERAPIST, RoleEnum.MEDICO, RoleEnum.ADMIN, RoleEnum.AGENDADOR);

    private static final Pattern RUTA_CANCELAR = Pattern.compile("^/api/citas/[^/]+/cancelar/?$");

    private static final Set<RoleEnum> CANCELAR_ROLES =
        Set.of(RoleEnum.PATIENT);

    private final TokenProvider tokenProvider;

    public CitasAuthorizationInterceptor(TokenProvider tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {

        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;

        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Falta el token de autenticacion");
        }

        String token = authorization.substring(BEARER_PREFIX.length()).trim();
        if (!tokenProvider.validateToken(token)) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Token invalido o expirado");
        }

        RoleEnum role;
        try {
            role = tokenProvider.getRoleFromToken(token);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Token con rol invalido");
        }

        if (role == null) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN, "El token no contiene un rol valido");
        }

        String path = request.getRequestURI();

        if (path.equals("/api/citas/agendar") || path.equals("/api/citas/agendar/")) {
            if (!"POST".equalsIgnoreCase(request.getMethod()) || !AGENDAR_ROLES.contains(role)) {
                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Solo un paciente puede agendar sus citas");
            }
            return true;
        }

        if (RUTA_CANCELAR.matcher(path).matches()) {
            if (!CANCELAR_ROLES.contains(role)) {
                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Solo un paciente puede cancelar sus citas");
            }
            return true;
        }

        // Debe evaluarse ANTES que "/api/citas/exportar", cuyo prefijo tambien lo cubre.
        if (path.equals("/api/citas") || path.equals("/api/citas/")
                || path.startsWith("/api/citas/exportar-agendador")) {
            if (!LISTADO_ROLES.contains(role)) {
                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Rol no autorizado para listar o exportar las citas");
            }
            return true;
        }

        if (path.startsWith("/api/citas/exportar")) {
            if (!EXPORT_ROLES.contains(role)) {
                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Rol no autorizado para exportar citas");
            }
            return true;
        }

        if (path.startsWith("/api/citas/paciente/")) {
            if (!HISTORIAL_ROLES.contains(role)) {
                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Rol no autorizado para consultar historial");
            }
            return true;
        }

        if (path.startsWith("/api/citas/pacientes/sugerencias")) {
            if (!SUGERENCIAS_ROLES.contains(role)) {
                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Rol no autorizado para consultar sugerencias de pacientes");
            }
            return true;
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ruta no autorizada");
    }
}