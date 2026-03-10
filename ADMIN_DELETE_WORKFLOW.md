# Admin User: Delete Category Workflow

When an **admin user** calls the delete API (e.g. `DELETE /api/admin/categories/1`), this is the full workflow — from request to database delete.

---

## Request

```http
DELETE /api/admin/categories/1
Authorization: Basic YWRtaW46YWRtaW4xMjM=
```

(Basic auth: username `admin`, password e.g. `admin123` — admin can be the seeded user or any user in DB with role `ADMIN`.)

---

## Step-by-step workflow

### Step 1: Spring Security filter chain

**File:** `config/SecurityConfig.java`

- Request hits the security filter chain.
- **HTTP Basic filter** decodes the header → username = `admin`, password = (raw password from request).
- Spring Security needs to authenticate this user.

---

### Step 2: Load admin user from database

**File:** `config/DbUserDetailsService.java`

Spring calls:

```java
UserDetailsService.loadUserByUsername("admin")
```

Your code:

```java
@Override
public UserDetails loadUserByUsername(String username) {
    User user = userRepository.findByUsername(username)   // ← DB: SELECT * FROM users WHERE username = 'admin'
        .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

    return new org.springframework.security.core.userdetails.User(
        user.getUsername(),
        user.getPassword(),   // stored BCrypt hash from DB
        Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + user.getRole()))  // ROLE_ADMIN
    );
}
```

- **Database:** `users` table is queried by `username`.
- Admin user (seeded or registered with role ADMIN) is loaded.
- Returned `UserDetails` has: username, **stored password hash**, authority `ROLE_ADMIN`.

---

### Step 3: Password check (inside Spring Security)

- Spring Security calls: `passwordEncoder.matches(rawPassword, user.getPassword())`.
- Raw password from the request is compared to the hash from the DB.
- If they match → authentication **success**.
- An **Authentication** object is created with principal `admin` and authority `ROLE_ADMIN`, and stored in **SecurityContext** for this request.

---

### Step 4: URL authorization check

**File:** `config/SecurityConfig.java`

```java
.requestMatchers("/api/admin/**").hasRole("ADMIN")
```

- Request path is `/api/admin/categories/1` → matches `/api/admin/**`.
- Rule requires `hasRole("ADMIN")` → user must have `ROLE_ADMIN`.
- Current user has `ROLE_ADMIN` → **allowed**.

---

### Step 5: Method-level check (@PreAuthorize)

**File:** `controller/CategoryController.java`

```java
@RequestMapping(value = "/admin/categories/{categoryId}", method = RequestMethod.DELETE)
@PreAuthorize("hasRole('ADMIN')")
public ResponseEntity<String> deleteCategory(@PathVariable Long categoryId) {
    try {
        String status = categoryService.deleteCategory(categoryId);   // ← Step 6
        return new ResponseEntity<>(status, HttpStatus.OK);
    } catch (ResponseStatusException e) {
        return new ResponseEntity<>(e.getMessage(), HttpStatus.NOT_FOUND);
    }
}
```

- Before the method runs, **method security** evaluates `@PreAuthorize("hasRole('ADMIN')")`.
- Current user has `ROLE_ADMIN` → **allowed**.
- `categoryId` = `1` (from path).

---

### Step 6: Service: find category, then delete from DB

**File:** `sevice/CategoryServiceImpl.java`

```java
@Override
public String deleteCategory(Long categoryId) {
    Category deleteCategories = categoryRepositories.findById(categoryId)   // ← DB: SELECT from categories
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found"));

    categoryRepositories.delete(deleteCategories);   // ← DB: DELETE from categories
    return "CategoryId " + categoryId + " deleted Successfully !!";
}
```

- **Find:** `CategoryRepositories.findById(1)` → JPA/Hibernate → `SELECT` from `categories` table. If not found → 404.
- **Delete:** `CategoryRepositories.delete(deleteCategories)` → JPA/Hibernate → `DELETE` from `categories` table.
- **Database:** H2 `categories` table is updated (row removed).

---

### Step 7: Response

- Service returns the message string.
- Controller returns `ResponseEntity<>(status, HttpStatus.OK)`.
- Client gets **HTTP 200** with body: `"CategoryId 1 deleted Successfully !!"`.

---

## Flow diagram (admin delete)

```
DELETE /api/admin/categories/1  +  Basic auth (admin / password)
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  SecurityConfig: filter chain                                   │
│  HTTP Basic filter extracts username + password                  │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  DbUserDetailsService.loadUserByUsername("admin")                │
│  → UserRepository.findByUsername("admin")  →  DB (users table)   │
│  → return UserDetails(admin, storedHash, ROLE_ADMIN)              │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  Spring Security: passwordEncoder.matches(raw, storedHash)        │
│  → success → set Authentication(admin, ROLE_ADMIN) in context    │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  URL rule: /api/admin/** → hasRole("ADMIN")  →  allowed          │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  CategoryController.deleteCategory(1)                            │
│  @PreAuthorize("hasRole('ADMIN')")  →  allowed                   │
│  → categoryService.deleteCategory(1)                             │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────────────┐
│  CategoryServiceImpl.deleteCategory(1)                            │
│  → categoryRepositories.findById(1)   →  DB (categories table)   │
│  → categoryRepositories.delete(category)  →  DB DELETE           │
└─────────────────────────────────────────────────────────────────┘
    │
    ▼
  Response: 200 OK  "CategoryId 1 deleted Successfully !!"
```

---

## Summary table

| Step | Where | What happens |
|------|--------|----------------|
| 1 | SecurityConfig | Filter chain; Basic auth decoded. |
| 2 | DbUserDetailsService | Load admin from **users** table (DB); return UserDetails with hash + ROLE_ADMIN. |
| 3 | Spring Security (internal) | `matches(rawPassword, storedHash)`; set Authentication in SecurityContext. |
| 4 | SecurityConfig | URL `/api/admin/**` → hasRole("ADMIN") → allowed. |
| 5 | CategoryController | @PreAuthorize("hasRole('ADMIN')") → allowed; call service. |
| 6 | CategoryServiceImpl | findById(categoryId) then delete(category) → **categories** table (DB). |
| 7 | Controller | Return 200 + message. |

So when any admin user performs a delete: they are **loaded from the DB** (users table), **password is checked** with the stored hash, **role is checked** (URL + @PreAuthorize), then the **category is deleted** from the **categories** table in the database.
