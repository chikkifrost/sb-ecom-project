package com.ecommerce.project.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * User account for login. Password field stores BCrypt hash only, never plain text.
 */
@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    /**
     * BCrypt hash of the password. Never store plain password here.
     */
    @Column(nullable = false)
    private String password;

    /**
     * Role name: USER or ADMIN (stored without ROLE_ prefix; added when building authorities).
     */
    @Column(nullable = false)
    private String role;
}
