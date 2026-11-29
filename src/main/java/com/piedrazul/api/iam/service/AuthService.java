package com.piedrazul.api.iam.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.piedrazul.api.iam.domain.RoleEnum;
import com.piedrazul.api.iam.domain.User;
import com.piedrazul.api.iam.dto.LoginRequest;
import com.piedrazul.api.iam.dto.TokenResponse;
import com.piedrazul.api.iam.exception.AuthException;
import com.piedrazul.api.iam.provider.IdentityProvider;
import com.piedrazul.api.iam.provider.PasswordHasher;
import com.piedrazul.api.iam.provider.TokenProvider;
import com.piedrazul.api.iam.repository.UserRepository;

/**
 * Orquesta la logica de negocio de registro y autenticacion del modulo iam.
 * Depende UNICAMENTE de las interfaces aprobadas (UserRepository,
 * PasswordHasher, TokenProvider). No conoce JPA, PostgreSQL, BCrypt ni JJWT
 */
@Service
public class AuthService {

    /**
     * Mensaje generico usado para login. Se utiliza tanto si el usuario no
     * existe como si la contrasena es incorrecta, para no revelar cual de las
     * dos condiciones ocurrio.
     */
    private static final String INVALID_CREDENTIALS_MESSAGE = "Credenciales invalidas";

    /**
     * Mensaje usado cuando password y confirmPassword no coinciden durante el
     * registro.
     */
    private static final String PASSWORDS_DO_NOT_MATCH_MESSAGE = "Las contrasenas no coinciden";

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final TokenProvider tokenProvider;
    private final IdentityProvider identityProvider;

    public AuthService(UserRepository userRepository,
            PasswordHasher passwordHasher,
            TokenProvider tokenProvider,
            IdentityProvider identityProvider) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.tokenProvider = tokenProvider;
        this.identityProvider = identityProvider;
    }

    /**
     * Registra un nuevo paciente. Recibe un User parcial (tipicamente
     * proveniente de UserMapper.toDomain(RegisterRequest)), con id y role en
     * null, y confirmPassword como parametro separado (nunca forma parte de
     * User). Flujo: (1) email duplicado, (2) password == confirmPassword, (3)
     * generar UUID, (4) asignar PATIENT, (5) hashear password, (6) persistir.
     * No retorna token: el paciente debe autenticarse por separado mediante
     * login().
     */
    public void registerPatient(User user, String confirmPassword) {
        registrar(user, confirmPassword, RoleEnum.PATIENT);
    }

    /**
     * Autentica a un usuario existente y genera su token de acceso. Usa el
     * mismo mensaje generico de AuthException tanto si el email no existe como
     * si la contrasena no coincide, para no revelar informacion sobre la
     * existencia de una cuenta.
     */
    public TokenResponse login(LoginRequest request) {
        Optional<User> foundUser = userRepository.findByEmail(request.getEmail());

        if (foundUser.isEmpty()) {
            throw new AuthException(INVALID_CREDENTIALS_MESSAGE);
        }

        User user = foundUser.get();

        if (!passwordHasher.matches(request.getPassword(), user.getPassword())) {
            throw new AuthException(INVALID_CREDENTIALS_MESSAGE);
        }

        String token = tokenProvider.generateToken(user);

        return new TokenResponse(token, user.getRole());
    }

    public void registerTherapist(User user, String confirmPassword) {
        registrar(user, confirmPassword, RoleEnum.THERAPIST);
    }

    /**
     * Alta de un usuario: la cuenta (credenciales y rol) se crea en Keycloak y
     * el perfil (cedula, telefono, etc.) se guarda en la base local. Si falla
     * el guardado local, se deshace la cuenta creada en Keycloak para no dejar
     * usuarios huerfanos.
     */
    private void registrar(User user, String confirmPassword, RoleEnum role) {
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new AuthException("El correo ya se encuentra registrado");
        }

        if (!user.getPassword().equals(confirmPassword)) {
            throw new AuthException(PASSWORDS_DO_NOT_MATCH_MESSAGE);
        }

        String contrasenaPlana = user.getPassword();
        String keycloakId = identityProvider.createUser(
                user.getEmail(), user.getNombreCompleto(), contrasenaPlana, role);

        try {
            user.setId(UUID.randomUUID().toString());
            user.setRole(role);
            user.setPassword(passwordHasher.hash(contrasenaPlana));
            userRepository.save(user);
        } catch (RuntimeException e) {
            identityProvider.deleteUser(keycloakId);
            throw e;
        }
    }

}
