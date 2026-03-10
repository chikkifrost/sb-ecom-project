package com.ecommerce.project.security;

/**
 * Roles for Role-Based Access Control (RBAC).
 * Spring Security expects role names with "ROLE_" prefix when using hasRole().
 */
public enum Role {
    USER("ROLE_USER"),
    ADMIN("ROLE_ADMIN");

    private final String authority;

    Role(String authority) {
        this.authority = authority;
    }

    public String getAuthority() {
        return authority;
    }
}
