# JWT (JSON Web Token) in This Project — Detailed Explanation

## What is a JWT?

A **JWT** is a signed string that carries **claims** (e.g. username, role, expiry). The server **creates** it when the user logs in and **validates** it on later requests. The client sends the same token in the `Authorization: Bearer <token>` header — no need to send username/password again.

---

## How JWT Works Here (High Level)

1. **Login:** Client sends username + password → server validates (DB + password hash) → server **creates a JWT** (containing username, role, expiry) and returns it.
2. **Other requests (e.g. delete):** Client sends **only the JWT** in `Authorization: Bearer <token>`. Server **validates** the token (signature + expiry) and trusts the identity inside it — **no database lookup** for the user on these requests.

So: **password is checked once at login**; after that, **the token is the proof of identity**.

---

## Parts of a JWT

A JWT has three parts separated by dots: `header.payload.signature`.

- **Header:** Algorithm (e.g. HS256) and type (JWT).
- **Payload:** **Claims** — in our app: `sub` (username), `role`, `iat` (issued at), `exp` (expiration).
- **Signature:** Server signs `header + payload` with a **secret key**. Anyone without the secret cannot forge a valid token.

We use **HMAC-SHA256** (HS256): the same secret is used to sign and verify. The secret is in `application.properties` (`jwt.secret`); in production use an env variable (e.g. `JWT_SECRET`).

---

## Flow in This Project

### Step 1: Client logs in (get a token)

**Request:**

```http
POST /api/public/login
Content-Type: application/json

{ "username": "admin", "password": "admin123" }
```

**What happens:**

1. **AuthController** receives the body and calls **AuthService.login(request)**.
2. **AuthService** calls **AuthenticationManager.authenticate(...)** with username and password.
3. Spring Security uses **UserDetailsService** (DbUserDetailsService) to load the user from the **database** and **PasswordEncoder.matches()** to check the password.
4. If valid, **AuthService** gets the authenticated user’s username and role, then calls **JwtUtil.generateToken(username, role)**.
5. **JwtUtil** builds a JWT with:
   - `sub` = username  
   - `role` = role (e.g. ADMIN)  
   - `iat` = current time  
   - `exp` = current time + expiration (e.g. 24 hours)  
   and **signs** it with the secret key.
6. The controller returns **LoginResponse** with the token, e.g.:

   ```json
   { "token": "eyJhbGc...", "type": "Bearer", "username": "admin", "role": "ADMIN" }
   ```

So the **only time** we hit the DB and check the password is **at login**. After that, the client stores the token (e.g. in memory or localStorage) and sends it on every request.

---

### Step 2: Client calls a protected API (e.g. delete) with the token

**Request:**

```http
DELETE /api/admin/categories/1
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

**What happens:**

1. **JwtAuthenticationFilter** (runs before Spring’s username/password filter):
   - Reads the `Authorization` header.
   - If it starts with `"Bearer "`, it takes the token string.
   - Calls **JwtUtil.isValid(token)** → parses the token and checks **signature** and **expiration** (no DB call).
   - If valid, gets **username** and **role** from the token’s payload.
   - Creates an **Authentication** (UsernamePasswordAuthenticationToken) with that username and role and sets it in **SecurityContextHolder**.
2. Spring Security then runs **authorization** (URL rules and `@PreAuthorize`). The current user is the one from the token (e.g. ADMIN), so `hasRole("ADMIN")` passes.
3. **CategoryController.deleteCategory(...)** runs and deletes the category.

So on **delete** (and any other protected API): **no database call for the user** — identity comes **only from the JWT**. The filter validates the token and fills the SecurityContext.

---

## Code Map: Where Each Thing Happens

| Step | File | What happens |
|------|------|----------------|
| **Login request** | AuthController | POST /api/public/login → authService.login(request) |
| **Validate password** | AuthService | authenticationManager.authenticate(...) → uses DbUserDetailsService + PasswordEncoder (DB + hash check) |
| **Create token** | AuthService | jwtUtil.generateToken(username, role) |
| **Build JWT string** | JwtUtil | Jwts.builder().subject(username).claim("role", role).expiration(...).signWith(secret).compact() |
| **Return token** | AuthController | ResponseEntity.ok(LoginResponse) with token |
| **Later request** | JwtAuthenticationFilter | Read "Bearer &lt;token&gt;" → jwtUtil.isValid(token) → get username/role from token → set Authentication in SecurityContext |
| **Validate token** | JwtUtil | parseAndValidate(token): verify signature and expiration, return claims (sub, role, etc.) |

---

## Why use JWT?

- **Stateless:** Server does not store sessions. Identity is in the token; the server only needs the secret to verify it.
- **Scalable:** Any server instance with the same secret can validate the token; no shared session store.
- **Client-friendly:** Same token works for web, mobile, or other clients; they just put it in the `Authorization` header.

---

## Security Notes

1. **Secret key:** Must be strong and kept secret. In production, use an env variable (e.g. `JWT_SECRET`), not a value committed in code or config.
2. **Expiration:** We set `jwt.expiration-ms` (e.g. 86400000 = 24 hours). After that, the token is rejected and the user must log in again.
3. **HTTPS:** Always use HTTPS in production so the token is not sent in clear text.
4. **Storage:** Client must store the token securely (e.g. memory, httpOnly cookie, or secure storage on mobile). Do not put it in URLs or logs.

---

## Summary

- **Login:** Username + password → validated with DB and password hash → server **issues a JWT** containing username and role, signed with a secret.
- **Other requests:** Client sends **JWT** in `Authorization: Bearer <token>`. **JwtAuthenticationFilter** validates the token and sets the user in SecurityContext; **no DB or password check** on these requests.
- **JwtUtil** is used to **create** tokens at login and **validate** them in the filter; the secret and expiration are in `application.properties` (`jwt.secret`, `jwt.expiration-ms`).

That is how JWT works in this project: one-time password check at login, then token-based authentication for all protected APIs.
