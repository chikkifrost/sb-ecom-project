# How Password "Encryption" Works in This Project

## Important: It’s Hashing, Not Encryption

Here we use **BCrypt**, which is a **one-way hash**, not reversible encryption.

- **Encryption:** reversible (you can decrypt to get the original).
- **Hashing:** one-way (you cannot get the original password back from the hash).

So we **never store** `admin123` or `user123`. We store a **hash** of them and later **verify** the login password against that hash.

---

## Where It’s Used

All password handling goes through one bean: **`PasswordEncoder`** (BCrypt).

**File:** `src/main/java/com/ecommerce/project/config/SecurityConfig.java`

```java
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

This bean is used in two places:

1. **When building users (at startup)** – to **hash** the password before storing it.
2. **When a user logs in** – to **check** the submitted password against the stored hash (inside Spring Security).

---

## 1. Storing the Password (Hashing at Startup)

When the `userDetailsService()` bean is created, the app hashes each password and stores the hash in the in-memory user.

```java
@Bean
public UserDetailsService userDetailsService() {
    UserDetails admin = User.builder()
        .username("admin")
        .password(passwordEncoder().encode("admin123"))   // ← Hash "admin123", store the hash
        .roles(Role.ADMIN.name())
        .build();

    UserDetails user = User.builder()
        .username("user")
        .password(passwordEncoder().encode("user123"))    // ← Hash "user123", store the hash
        .roles(Role.USER.name())
        .build();

    return new InMemoryUserDetailsManager(admin, user);
}
```

What happens:

- `passwordEncoder().encode("admin123")`:
  - BCrypt takes the plain password `"admin123"`.
  - Generates a **random salt** (different each time).
  - Runs the BCrypt algorithm with that salt.
  - Returns a **string** like:  
    `$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy`
- That string is what we store as the user’s “password” in `UserDetails`. The real password `admin123` is never kept.

So in memory we have something like:

- username: `admin`  
- password: `$2a$10$N9qo8uLOickgx2ZMRZoMye...` (hash of `admin123`)

---

## 2. Checking the Password (When User Logs In)

When someone sends a request with Basic auth (e.g. username `admin`, password `admin123`):

1. Spring Security calls `UserDetailsService.loadUserByUsername("admin")`.
2. Your `InMemoryUserDetailsManager` returns the admin `UserDetails` (with the **stored hash**).
3. Spring Security then checks the password using the same `PasswordEncoder`:

   - It calls:  
     `passwordEncoder().matches("admin123", storedHash)`
   - **`matches(rawPassword, encodedPassword)`**:
     - Takes the **raw** password from the request: `"admin123"`.
     - Takes the **stored** value: the BCrypt hash string.
     - BCrypt **reads the salt** from the stored hash, hashes the raw password with that same salt, and compares the result with the stored hash.
   - If they match → login success. If not → 401.

So:

- **Encode (once):** `encode("admin123")` → store the returned hash.
- **Verify (every login):** `matches("admin123", storedHash)` → true/false.

You never decrypt anything; you only compare a new hash of the submitted password with the stored hash.

---

## Flow Diagram

```
┌─────────────────────────────────────────────────────────────────┐
│  AT STARTUP (when SecurityConfig beans are created)              │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  passwordEncoder().encode("admin123")                            │
│           │                                                      │
│           ▼                                                      │
│  BCrypt:  "admin123" + random salt  →  hash  →  "$2a$10$..."     │
│           │                                                      │
│           ▼                                                      │
│  Store in UserDetails:  password = "$2a$10$..."                   │
│  (plain "admin123" is never stored)                               │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│  WHEN USER LOGS IN (e.g. Basic auth: admin / admin123)           │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  1. Request: password = "admin123" (raw)                         │
│  2. Load UserDetails for "admin" → stored password = "$2a$10$..." │
│  3. passwordEncoder().matches("admin123", "$2a$10$...")          │
│           │                                                      │
│           ▼                                                      │
│  BCrypt:  take salt from "$2a$10$...", hash "admin123" with it,  │
│           compare result with stored hash                         │
│           │                                                      │
│           ▼                                                      │
│  Same → true  →  authentication success                          │
│  Different → false  →  401 Unauthorized                          │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

---

## Summary

| Question | Answer |
|----------|--------|
| What is used? | **BCrypt** via Spring’s `BCryptPasswordEncoder` (hashing, not encryption). |
| Where is it configured? | `SecurityConfig.passwordEncoder()` bean. |
| When do we hash? | When building users in `userDetailsService()` – `encode("admin123")` and `encode("user123")`. |
| When do we verify? | On every login – Spring Security calls `matches(rawPassword, storedHash)` using the same `PasswordEncoder`. |
| Is the real password stored? | No. Only the BCrypt hash is stored. |
| Can we get the password back from the hash? | No. BCrypt is one-way. |

So in this project, “encryption” is **password hashing with BCrypt**: we store a hash and only check that the login password matches that hash.
