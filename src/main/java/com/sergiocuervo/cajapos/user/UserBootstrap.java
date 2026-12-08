package com.sergiocuervo.cajapos.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Crea los usuarios iniciales la primera vez que arranca la aplicación (base vacía).
 * Las contraseñas vienen de variables de entorno, no del código ni de las migraciones.
 */
@Component
public class UserBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(UserBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final BootstrapProperties properties;

    public UserBootstrap(UserRepository userRepository, PasswordEncoder passwordEncoder,
                         BootstrapProperties properties) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        create(properties.admin(), "Administrador", Role.ADMIN);
        create(properties.cashier(), "Cajero de prueba", Role.CASHIER);
    }

    private void create(Account account, String fullName, Role role) {
        if (account == null || !StringUtils.hasText(account.username()) || !StringUtils.hasText(account.password())) {
            return;
        }
        userRepository.save(new User(account.username(), passwordEncoder.encode(account.password()), fullName, role));
        log.info("Usuario inicial creado: {} ({})", account.username(), role);
    }

    @ConfigurationProperties(prefix = "app.bootstrap")
    public record BootstrapProperties(Account admin, Account cashier) {
    }

    public record Account(String username, String password) {
    }
}
