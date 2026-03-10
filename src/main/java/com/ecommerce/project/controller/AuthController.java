package com.ecommerce.project.controller;

import com.ecommerce.project.dto.LoginRequest;
import com.ecommerce.project.dto.LoginResponse;
import com.ecommerce.project.dto.RegisterRequest;
import com.ecommerce.project.model.User;
import com.ecommerce.project.sevice.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Registration endpoint. When a new user submits a password here,
 * AuthService hashes it and saves only the hash to the DB.
 */
@RestController
@RequestMapping("/api/public")
public class AuthController {

    @Autowired
    private AuthService authService;

    /**
     * Register a new user. Request body: { "username": "...", "password": "...", "role": "USER" }.
     * Password is hashed in AuthService.register() — never stored in plain text.
     */
    @PostMapping("/register")
    public ResponseEntity<User> register(@RequestBody RegisterRequest request) {
        User user = authService.register(request);
        // Don't expose the stored hash in response; clear it for response
        user.setPassword("[PROTECTED]");
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    /**
     * Login with username and password. Returns a JWT; use it in subsequent requests as:
     * Authorization: Bearer &lt;token&gt;
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }
}
