package com.sergiocuervo.cajapos.user;

import com.sergiocuervo.cajapos.shared.BusinessRuleException;
import com.sergiocuervo.cajapos.shared.NotFoundException;
import com.sergiocuervo.cajapos.user.UserDtos.CreateUserRequest;
import com.sergiocuervo.cajapos.user.UserDtos.UserResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new BusinessRuleException("El usuario " + request.username() + " ya existe");
        }
        User user = new User(request.username(), passwordEncoder.encode(request.password()),
                request.fullName(), request.role());
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        return userRepository.findAllByOrderByUsernameAsc().stream().map(UserResponse::from).toList();
    }

    /** Desactivar en lugar de borrar: las ventas y cajas antiguas siguen apuntando al usuario. */
    @Transactional
    public UserResponse deactivate(Long id, Long requesterId) {
        if (id.equals(requesterId)) {
            throw new BusinessRuleException("No puedes desactivar tu propio usuario");
        }
        User user = getActiveUser(id);
        user.deactivate();
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public User getActiveUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("No existe el usuario " + id));
        if (!user.isActive()) {
            throw new BusinessRuleException("El usuario " + user.getUsername() + " está desactivado");
        }
        return user;
    }
}
