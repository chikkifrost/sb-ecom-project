# RBAC (Role-Based Access Control)

## Overview

- **`/api/admin/**`** — requires **ADMIN** role (e.g. delete category).
- **`/api/public/**`** — requires **any authenticated user** (USER or ADMIN): GET/POST/PUT categories.
- **`/h2-console/**`** — allowed without authentication (development only).

## Default Users (In-Memory)

| Username | Password  | Role  | Access                          |
|----------|-----------|-------|----------------------------------|
| admin    | admin123   | ADMIN | All endpoints                    |
| user     | user123    | USER  | `/api/public/**` only            |

## How to Test (HTTP Basic Auth)

### 1. As **user** (USER role)

```bash
# Allowed: get categories
curl -u user:user123 http://localhost:8080/api/public/categories

# Allowed: create category
curl -u user:user123 -X POST http://localhost:8080/api/public/categories \
  -H "Content-Type: application/json" -d '{"categoryName":"Books"}'

# Forbidden (403): delete is admin-only
curl -u user:user123 -X DELETE http://localhost:8080/api/admin/categories/1
```

### 2. As **admin** (ADMIN role)

```bash
# Allowed: delete category
curl -u admin:admin123 -X DELETE http://localhost:8080/api/admin/categories/1
```

### 3. No credentials

```bash
# 401 Unauthorized
curl http://localhost:8080/api/public/categories
```

## Implementation Details

- **SecurityConfig**: URL-based rules + HTTP Basic auth; BCrypt for passwords.
- **Role enum**: `USER`, `ADMIN` (authority format `ROLE_USER`, `ROLE_ADMIN`).
- **Method security**: `@PreAuthorize("hasRole('ADMIN')")` on delete endpoint (in addition to URL rules).
- **CSRF**: Disabled for `/api/**` and `/h2-console/**` (REST API).

## Files Added/Updated

- `pom.xml` — `spring-boot-starter-security`
- `config/SecurityConfig.java` — Security filter chain, in-memory users, password encoder
- `security/Role.java` — Role enum
- `controller/CategoryController.java` — `@PreAuthorize("hasRole('ADMIN')")` on delete
- `application.properties` — Comment documenting default users
