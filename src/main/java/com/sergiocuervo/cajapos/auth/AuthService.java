package com.sergiocuervo.cajapos.auth;

import com.sergiocuervo.cajapos.auth.AuthDtos.LoginRequest;
import com.sergiocuervo.cajapos.auth.AuthDtos.LoginResponse;
import com.sergiocuervo.cajapos.auth.TokenService.IssuedToken;
import com.sergiocuervo.cajapos.user.User;
import com.sergiocuervo.cajapos.user.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** El mismo mensaje para usuario inexistente o clave errada: no se revela cuál falló. */
    private static final String INVALID_CREDENTIALS = "Usuario o contraseña incorrectos";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .filter(User::isActive)
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException(INVALID_CREDENTIALS));

        IssuedToken token = tokenService.issue(user);
        return new LoginResponse(token.value(), "Bearer", token.expiresAt(),
                user.getUsername(), user.getFullName(), user.getRole());
    }
}
