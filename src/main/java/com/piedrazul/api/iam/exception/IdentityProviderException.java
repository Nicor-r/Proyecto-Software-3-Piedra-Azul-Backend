package com.piedrazul.api.iam.exception;

/**
 * El sistema de identidad (Keycloak) no esta disponible o respondio con un
 * error inesperado. Se traduce a 503 en la capa de controladores.
 */
public class IdentityProviderException extends RuntimeException {

    public IdentityProviderException(String message) {
        super(message);
    }

    public IdentityProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
