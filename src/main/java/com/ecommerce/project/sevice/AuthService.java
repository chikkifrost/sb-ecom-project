package com.ecommerce.project.sevice;

import com.ecommerce.project.dto.LoginRequest;
import com.ecommerce.project.dto.LoginResponse;
import com.ecommerce.project.dto.RegisterRequest;
import com.ecommerce.project.model.User;
import com.ecommerce.project.repositories.UserRepository;
import com.ecommerce.project.security.JwtUtil;
import com.ecommerce.project.security.Role;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Handles registration: hashes the new user's password and saves to DB.
 * This is where "when a new user enters a password, hashing is done" — in register().
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
    }

    /**
     * Login: validate username/password, then issue a JWT. No token is stored on server — client sends it back in header.
     */
    public LoginResponse login(LoginRequest request) {
        if (request.getUsername() == null || request.getUsername().isBlank() ||
            request.getPassword() == null || request.getPassword().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username and password are required");
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        String username = authentication.getName();
        String role = authentication.getAuthorities().stream()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .findFirst()
                .orElse(Role.USER.name());

        String token = jwtUtil.generateToken(username, role);
        return new LoginResponse(token, "Bearer", username, role);
    }

    /**
     * Register a new user. The plain password is hashed here and only the hash is stored.
     * Workflow: raw password → passwordEncoder.encode() → save hash in DB.
     */
    public User register(RegisterRequest request) {
        if (request.getUsername() == null || request.getUsername().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username is required");
        }
        if (request.getPassword() == null || request.getPassword().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is required");
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }

        String roleName = (request.getRole() != null && !request.getRole().isBlank())
            ? request.getRole().toUpperCase()
            : Role.USER.name();
        if (!roleName.equals(Role.USER.name()) && !roleName.equals(Role.ADMIN.name())) {
            roleName = Role.USER.name();
        }

        // —— HASHING HAPPENS HERE ——
        // Plain password from request → encode (BCrypt) → we store only this hash
        String encodedPassword = passwordEncoder.encode(request.getPassword());

        User user = new User();
        user.setUsername(request.getUsername().trim());
        user.setPassword(encodedPassword);  // store hash, never plain
        user.setRole(roleName);

        return userRepository.save(user);
    }
}
