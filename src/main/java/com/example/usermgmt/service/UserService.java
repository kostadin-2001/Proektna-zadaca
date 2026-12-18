package com.example.usermgmt.service;

import com.example.usermgmt.dto.CreateUserRequest;
import com.example.usermgmt.dto.RegisterRequest;
import com.example.usermgmt.dto.UserResponse;
import com.example.usermgmt.entity.Role;
import com.example.usermgmt.entity.User;
import com.example.usermgmt.exception.ApiException;
import com.example.usermgmt.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository repo;
    private final PasswordEncoder encoder;

    public UserService(UserRepository repo, PasswordEncoder encoder) {
        this.repo = repo;
        this.encoder = encoder;
    }

    /** Public self-registration: always creates a MEMBER. */
    @Transactional
    public UserResponse register(RegisterRequest req) {
        User u = create(req.username(), req.email(), req.password(), Role.MEMBER);
        log.info("User registered: username={} role={}", u.getUsername(), u.getRole());
        return UserResponse.from(u);
    }

    /** SUPER_ADMIN only: create a user with any role. */
    @Transactional
    public UserResponse createByAdmin(CreateUserRequest req, String actor) {
        User u = create(req.username(), req.email(), req.password(), req.role());
        log.info("User created by admin: actor={} username={} role={}", actor, u.getUsername(), u.getRole());
        return UserResponse.from(u);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return repo.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return UserResponse.from(get(id));
    }

    @Transactional(readOnly = true)
    public UserResponse findByUsername(String username) {
        return UserResponse.from(repo.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found")));
    }

    @Transactional
    public UserResponse changeRole(Long id, Role role, String actor) {
        User u = get(id);
        if (u.getRole() == Role.SUPER_ADMIN && role != Role.SUPER_ADMIN) {
            ensureNotLastSuperAdmin();
        }
        Role old = u.getRole();
        u.setRole(role);
        log.info("Role changed: actor={} username={} from={} to={}", actor, u.getUsername(), old, role);
        return UserResponse.from(u);
    }

    @Transactional
    public UserResponse setEnabled(Long id, boolean enabled, String actor) {
        User u = get(id);
        if (!enabled && u.getRole() == Role.SUPER_ADMIN) {
            ensureNotLastSuperAdmin();
        }
        u.setEnabled(enabled);
        log.info("User {}: actor={} username={}", enabled ? "enabled" : "disabled", actor, u.getUsername());
        return UserResponse.from(u);
    }

    @Transactional
    public void delete(Long id, String actor) {
        User u = get(id);
        if (u.getRole() == Role.SUPER_ADMIN) {
            ensureNotLastSuperAdmin();
        }
        repo.delete(u);
        log.info("User deleted: actor={} username={}", actor, u.getUsername());
    }

    private User create(String username, String email, String rawPassword, Role role) {
        if (repo.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "Username already taken");
        }
        if (repo.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        }
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setPassword(encoder.encode(rawPassword));
        u.setRole(role);
        return repo.save(u);
    }

    private User get(Long id) {
        return repo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private void ensureNotLastSuperAdmin() {
        if (repo.countByRole(Role.SUPER_ADMIN) <= 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot remove the last SUPER_ADMIN");
        }
    }
}
