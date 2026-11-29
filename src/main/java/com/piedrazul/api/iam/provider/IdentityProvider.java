package com.piedrazul.api.iam.provider;

import com.piedrazul.api.iam.domain.RoleEnum;

/**
 * Contrato del sistema externo de identidad (Keycloak) donde viven las
 * credenciales y los roles de los usuarios. AuthService depende UNICAMENTE de
 * esta interfaz y no conoce HTTP ni la API de administracion de Keycloak.
 */
public interface IdentityProvider {

    /**
     * Crea la cuenta del usuario en el proveedor de identidad con su contrasena
     * y su rol, y devuelve el identificador asignado.
     *
     * @throws com.piedrazul.api.iam.exception.AuthException si el correo ya existe
     *         o los datos no son aceptados
     * @throws com.piedrazul.api.iam.exception.IdentityProviderException si el
     *         proveedor no esta disponible
     */
    String createUser(String email, String nombreCompleto, String password, RoleEnum role);

    /**
     * Elimina una cuenta creada por createUser. Se usa para deshacer el alta
     * cuando falla el guardado del perfil local. Nunca lanza excepciones.
     */
    void deleteUser(String userId);
}
