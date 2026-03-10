package com.ecommerce.project.config;

import com.ecommerce.project.model.User;
import com.ecommerce.project.repositories.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;

/**
 * Loads users from the database for login.
 * When a user logs in, Spring Security calls loadUserByUsername → we return UserDetails
 * with the stored hash → Spring Security uses PasswordEncoder.matches(raw, hash) to verify.
 */
@Service
public class DbUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public DbUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        // UserDetails with stored password (hash) and role
        return new org.springframework.security.core.userdetails.User(
            user.getUsername(),
            user.getPassword(),   // stored BCrypt hash — matches() will compare against this
            Collections.singletonList(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + user.getRole()))
        );
    }
}
