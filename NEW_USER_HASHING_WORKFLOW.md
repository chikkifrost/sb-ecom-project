# New User Registration: Password Hashing Code Workflow

When a **new user** submits a password (e.g. via register API), the password is **hashed once** and **only the hash** is stored. Here is the exact code flow.

---

## 1. Client sends registration request

Example:

```http
POST /api/public/register
Content-Type: application/json

{
  "username": "john",
  "password": "mySecretPass123",
  "role": "USER"
}
```

No login required — `/api/public/register` is `permitAll()` in `SecurityConfig`.

---

## 2. Controller receives the request

**File:** `controller/AuthController.java`

```java
@PostMapping("/register")
public ResponseEntity<User> register(@RequestBody RegisterRequest request) {
    User user = authService.register(request);   // ← delegates to service
    user.setPassword("[PROTECTED]");
    return ResponseEntity.status(HttpStatus.CREATED).body(user);
}
```

- `RegisterRequest` has: `username`, `password` (plain), `role`.
- The **plain password** is only in memory in this request; it is never logged or stored as-is.

---

## 3. Service hashes the password and saves the user

**File:** `sevice/AuthService.java`

```java
public User register(RegisterRequest request) {
    // ... validation (username/password not blank, username unique) ...

    // —— HASHING HAPPENS HERE ——
    String encodedPassword = passwordEncoder.encode(request.getPassword());

    User user = new User();
    user.setUsername(request.getUsername().trim());
    user.setPassword(encodedPassword);   // store hash only
    user.setRole(roleName);

    return userRepository.save(user);   // hash saved to DB
}
```

- `passwordEncoder` is the same `BCryptPasswordEncoder` bean from `SecurityConfig`.
- `encode(plainPassword)` returns a BCrypt hash string (e.g. `$2a$10$...`).
- Only `encodedPassword` is written to the `User` entity and then to the database.

So in code, the flow is:

1. `request.getPassword()` → plain password from the request.
2. `passwordEncoder.encode(...)` → BCrypt hash.
3. `user.setPassword(encodedPassword)` and `userRepository.save(user)` → hash stored in DB.

---

## 4. Database stores only the hash

**File:** `model/User.java`

```java
/**
 * BCrypt hash of the password. Never store plain password here.
 */
@Column(nullable = false)
private String password;
```

**File:** `repositories/UserRepository.java`

```java
// JpaRepository saves the User entity → Hibernate writes to table "users"
```

So the `users` table has a row like:

- `username`: `john`
- `password`: `$2a$10$N9qo8uLOickgx2ZMRZoMye...` (hash)
- `role`: `USER`

The plain password `mySecretPass123` is **never** stored anywhere.

---

## 5. When the new user logs in later

1. Client sends a request with Basic auth: username `john`, password `mySecretPass123`.
2. Spring Security calls `UserDetailsService.loadUserByUsername("john")`.
3. **File:** `config/DbUserDetailsService.java`

   ```java
   User user = userRepository.findByUsername(username)...
   return new org.springframework.security.core.userdetails.User(
       user.getUsername(),
       user.getPassword(),   // stored hash
       Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + user.getRole()))
   );
   ```

4. Spring Security (inside `DaoAuthenticationProvider`) then calls:
   - `passwordEncoder.matches("mySecretPass123", storedHash)`.
5. BCrypt compares the submitted password with the stored hash → if they match, login succeeds.

So:

- **Registration:** plain password → `encode()` → store hash in DB.
- **Login:** plain password + stored hash → `matches()` (no decryption).

---

## Flow summary (code → DB)

```
POST /api/public/register  { "username": "john", "password": "mySecretPass123" }
    │
    ▼
AuthController.register(request)
    │
    ▼
AuthService.register(request)
    │
    ├─► passwordEncoder.encode(request.getPassword())
    │       │  (BCrypt: "mySecretPass123" → "$2a$10$...")
    │       ▼
    ├─► user.setPassword(encodedPassword)
    │
    └─► userRepository.save(user)   →  INSERT INTO users (username, password, role) ...
                                            password column = hash only
```

---

## Files involved (in order)

| Step | File | What happens |
|------|------|----------------|
| 1 | `SecurityConfig` | `/api/public/register` is `permitAll()`. |
| 2 | `AuthController` | Receives `RegisterRequest`, calls `authService.register(request)`. |
| 3 | `AuthService` | Validates, then `passwordEncoder.encode(password)` → hash. |
| 4 | `AuthService` | Builds `User`, sets `user.setPassword(encodedPassword)`, calls `userRepository.save(user)`. |
| 5 | `PasswordEncoder` (bean) | `BCryptPasswordEncoder.encode()` produces the hash. |
| 6 | `UserRepository` | `save(user)` → JPA/Hibernate writes to `users` table. |
| 7 | `User` entity | `password` field holds the hash; DB stores only that. |

So for a new user, hashing is done in **AuthService.register()** with **passwordEncoder.encode()**, and only the resulting hash is stored in the database.
