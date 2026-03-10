# Delete API Workflow: How “Is this user admin?” is checked

## Important: Your project does **not** use the database for users

Right now, users (`admin`, `user`) and their roles are **in memory** only. They are defined in `SecurityConfig` via `InMemoryUserDetailsManager`. So when an admin hits the delete API, **nothing is read from the database** to decide “is this user admin?” — that comes from the in-memory user store.

Below is the **actual workflow** in your app, then how it would change if you stored users in the DB.

---

## Current workflow (in-memory users)

When an **admin** user calls **DELETE /api/admin/categories/1** with HTTP Basic auth (`admin` / `admin123`), this is what happens step by step.

### Step 1: Request arrives

```
Client sends:
  DELETE /api/admin/categories/1
  Header: Authorization: Basic YWRtaW46YWRtaW4xMjM=  (base64 of "admin:admin123")
```

### Step 2: Spring Security filter chain

The request goes through Spring Security’s filters. The important one here is the **authentication filter** (e.g. for HTTP Basic).

- It sees the `Authorization` header.
- It decodes Basic auth and gets **username** = `admin`, **password** = `admin123`.

### Step 3: Load user (from memory, not DB)

Spring Security needs to answer: “Who is user `admin` and what are his authorities?”

It calls:

```text
UserDetailsService.loadUserByUsername("admin")
```

In your app, `UserDetailsService` is the **InMemoryUserDetailsManager** from `SecurityConfig`:

- It holds a map of users created in code (admin, user).
- It does **not** call the database.
- For `"admin"` it returns a `UserDetails` object with:
  - username: `admin`
  - password: (BCrypt hash of `admin123`)
  - authorities: `["ROLE_ADMIN"]`

So “is this user admin?” is answered from **this in-memory user**, not from any table.

### Step 4: Check password

Spring Security:

- Takes the password from the request: `admin123`.
- Uses your `PasswordEncoder` (BCrypt) to compare it with the password stored in the `UserDetails` from step 3.
- If they match → authentication **success**.
- It builds an **Authentication** object (e.g. `UsernamePasswordAuthenticationToken`) with:
  - principal: username `admin`
  - authorities: `["ROLE_ADMIN"]`
- Puts this **Authentication** in the **SecurityContext** for the rest of the request.

Still no database involved.

### Step 5: URL rule check (optional, same request)

Before your controller runs, the security chain also checks URL rules from `SecurityConfig`:

- Request is `/api/admin/**` → rule says `hasRole("ADMIN")`.
- Spring looks at the current **Authentication** in SecurityContext.
- Authorities contain `ROLE_ADMIN` → **allowed**.

### Step 6: Method security (@PreAuthorize)

When the request reaches the controller method:

- `@PreAuthorize("hasRole('ADMIN')")` runs.
- Again it uses the **Authentication** in SecurityContext (same one from step 4).
- It checks: does this principal have authority `ROLE_ADMIN`? Yes → **allowed**.

### Step 7: Controller and Category DB

Only now does your **controller** run and call the **service**, which uses **CategoryRepositories** to **delete the category** from the **database**. So:

- **User/role check**: from **memory** (InMemoryUserDetailsManager).
- **Category delete**: from **database** (H2, via JPA).

So for “how does it check from the database when an admin tries to delete?”:

- It **does not** check the database to see “is this user admin?” — that comes from in-memory users.
- It **does** use the database only to perform the actual category delete (find category by id, then delete).

---

## End-to-end flow (current, in-memory)

```text
DELETE /api/admin/categories/1  +  Basic auth (admin / admin123)
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  Spring Security filter chain                                   │
│  1. Decode Basic auth → username "admin", password "admin123"   │
│  2. loadUserByUsername("admin")                                 │
│       → InMemoryUserDetailsManager (no DB)                      │
│       → returns UserDetails: admin, encoded password, [ROLE_ADMIN] │
│  3. PasswordEncoder.matches("admin123", stored) → success       │
│  4. Set Authentication(admin, [ROLE_ADMIN]) in SecurityContext │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  URL security: /api/admin/** → hasRole("ADMIN")                 │
│  Current user has ROLE_ADMIN → allowed                           │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  @PreAuthorize("hasRole('ADMIN')")                               │
│  Current user has ROLE_ADMIN → allowed                           │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  CategoryController.deleteCategory(1)                           │
│  → CategoryService.deleteCategory(1)                            │
│  → CategoryRepositories.findById(1)  ← database (H2)           │
│  → CategoryRepositories.delete(...)   ← database (H2)            │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
  Response 200 + "CategoryId 1 deleted Successfully !!"
```

So: **user/role = memory**, **category delete = database**.

---

## If you stored users in the database

If you had a **User** table (and maybe Role table) and wanted to “check from the database” whether the user is admin, the flow would change only in **how** the user and his role are loaded.

### What you’d add

- **User** entity (e.g. id, username, password, role).
- **UserRepository** (JPA).
- A **custom UserDetailsService** that uses `UserRepository` instead of in-memory map.

Example (conceptual):

```java
@Service
public class DbUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = userRepository.findByUsername(username)  // ← DB query
            .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return new org.springframework.security.core.userdetails.User(
            user.getUsername(),
            user.getEncodedPassword(),
            user.getAuthorities()  // e.g. from user.getRole() → "ROLE_ADMIN"
        );
    }
}
```

### Workflow with DB-backed users

- Step 1–2: Same (request + Basic auth decoded).
- Step 3: `loadUserByUsername("admin")` is handled by **DbUserDetailsService** → **database query** to get admin user and his role → build `UserDetails` with `ROLE_ADMIN`.
- Step 4–7: Unchanged. Password check still in memory (comparing with the password from the `UserDetails` you just loaded from DB). Role check still uses `Authentication.getAuthorities()` (filled from that `UserDetails`). Controller and category delete still use the **category** database.

So the only difference is: “where does the admin user and ROLE_ADMIN come from?” — **memory** (current) vs **database** (with custom `UserDetailsService`).

---

## Short answers

| Question | Answer |
|----------|--------|
| When admin hits delete API, does it check from the database if he is admin? | **No.** In your current setup, “is this user admin?” comes from **in-memory** users in `SecurityConfig`, not from the DB. |
| Where is “admin” and “ROLE_ADMIN” defined? | In `SecurityConfig.userDetailsService()` (InMemoryUserDetailsManager). |
| What is checked from the database? | Only the **category** (find by id, then delete). User/role are not read from the DB. |
| How would it check from the database? | By replacing in-memory users with a **custom UserDetailsService** that loads the user (and role) from a **User** table via a repository. |

So the workflow when an admin deletes is: **authenticate using in-memory user and role → then use the database only to delete the category.**
