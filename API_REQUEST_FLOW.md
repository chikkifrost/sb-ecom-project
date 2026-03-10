# API Request Flow: Files and Code in Execution Order

Example: **DELETE /api/admin/categories/1** with Basic auth `admin` / `admin123`

---

## Flow Overview

```
HTTP Request
    → Spring Security (SecurityConfig)
    → Controller (CategoryController)
    → Service (CategoryServiceImpl)
    → Repository (CategoryRepositories)
    → Database (H2) via JPA/Hibernate
    → Response
```

---

## Step 1: Request enters the application

**What runs:** Spring’s `DispatcherServlet` receives the request and runs the **Security filter chain** defined in `SecurityConfig`.

**File:** `src/main/java/com/ecommerce/project/config/SecurityConfig.java`

```java
@Bean
public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/admin/**").hasRole("ADMIN")   // ← Your request matches here
            .requestMatchers("/api/public/**").authenticated()
            .requestMatchers("/h2-console/**").permitAll()
            .anyRequest().authenticated()
        )
        .httpBasic(httpBasic -> {})   // ← Basic auth is enabled, so filter extracts admin/admin123
        .csrf(csrf -> csrf
            .ignoringRequestMatchers("/api/**", "/h2-console/**")
        )
        .headers(headers -> headers
            .frameOptions(frame -> frame.sameOrigin())
        );
    return http.build();
}
```

- Filter chain runs (built by the above config).
- HTTP Basic filter decodes `Authorization` → username `admin`, password `admin123`.

---

## Step 2: Load user and check password

**What runs:** Spring Security calls `UserDetailsService.loadUserByUsername("admin")`. Your app uses the bean from `SecurityConfig`.

**File:** `src/main/java/com/ecommerce/project/config/SecurityConfig.java`

```java
@Bean
public UserDetailsService userDetailsService() {
    UserDetails admin = User.builder()
        .username("admin")
        .password(passwordEncoder().encode("admin123"))
        .roles(Role.ADMIN.name())   // ← "ADMIN" → stored as ROLE_ADMIN
        .build();

    UserDetails user = User.builder()
        .username("user")
        .password(passwordEncoder().encode("user123"))
        .roles(Role.USER.name())
        .build();

    return new InMemoryUserDetailsManager(admin, user);   // ← loadUserByUsername("admin") returns admin
}
```

**File:** `src/main/java/com/ecommerce/project/security/Role.java`

```java
public enum Role {
    USER("ROLE_USER"),
    ADMIN("ROLE_ADMIN");   // ← Role.ADMIN.name() = "ADMIN"

    private final String authority;
    // ...
}
```

- `InMemoryUserDetailsManager.loadUserByUsername("admin")` returns the admin `UserDetails` (no DB).
- Password is checked with `PasswordEncoder` (BCrypt).
- Authentication is set in SecurityContext with principal `admin` and authority `ROLE_ADMIN`.

---

## Step 3: URL and method security check

- Filter chain checks: `/api/admin/**` → `hasRole("ADMIN")` → current user has `ROLE_ADMIN` → allowed.
- Request reaches the controller. Before `deleteCategory` runs, **method security** runs.

**File:** `src/main/java/com/ecommerce/project/controller/CategoryController.java`

```java
@RequestMapping(value = "/admin/categories/{categoryId}", method = RequestMethod.DELETE)
@PreAuthorize("hasRole('ADMIN')")   // ← Check: user has ROLE_ADMIN → allow
public ResponseEntity<String> deleteCategory(@PathVariable Long categoryId){
    try {
        String status = categoryService.deleteCategory(categoryId);   // ← Step 4
        return new ResponseEntity<>(status, HttpStatus.OK);
    } catch (ResponseStatusException e){
        return new ResponseEntity<>(e.getMessage(), HttpStatus.NOT_FOUND);
    }
}
```

- `@PreAuthorize("hasRole('ADMIN')")` passes.
- `categoryId` = `1` (from path `/api/admin/categories/1`).

---

## Step 4: Controller calls service

**File:** `src/main/java/com/ecommerce/project/controller/CategoryController.java`

```java
String status = categoryService.deleteCategory(categoryId);
```

**Interface:** `src/main/java/com/ecommerce/project/sevice/CategoryService.java`

```java
public interface CategoryService {
    String deleteCategory(Long categoryId);
    // ...
}
```

- Invocation goes to the implementation bean.

---

## Step 5: Service implementation runs

**File:** `src/main/java/com/ecommerce/project/sevice/CategoryServiceImpl.java`

```java
@Override
public String deleteCategory(Long categoryId) {
    Category deleteCategories = categoryRepositories.findById(categoryId)   // ← Step 6a: DB read
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Resource not found"));

    categoryRepositories.delete(deleteCategories);   // ← Step 6b: DB delete
    return "CategoryId " + categoryId + " deleted Successfully !!";
}
```

- `categoryRepositories` is injected from Step 6 (Spring Data JPA).

---

## Step 6: Repository talks to database (JPA / Hibernate / H2)

**File:** `src/main/java/com/ecommerce/project/repositories/CategoryRepositories.java`

```java
public interface CategoryRepositories extends JpaRepository<Category, Long> {
}
```

- `findById(categoryId)` and `delete(deleteCategories)` are provided by Spring Data JPA.
- Spring uses the **Category** entity to generate SQL and Hibernate runs it against H2.

**File:** `src/main/java/com/ecommerce/project/model/Category.java`

```java
@Entity(name = "categories")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Category {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long categoryId;
    private String categoryName;
}
```

- Hibernate maps `Category` to table `categories` in H2.
- `findById(1L)` → SELECT; `delete(entity)` → DELETE.

---

## Step 7: Response back

- Service returns `"CategoryId 1 deleted Successfully !!"`.
- Controller wraps it in `ResponseEntity<>(status, HttpStatus.OK)`.
- Spring sends **HTTP 200** with that string in the body.

---

## File order summary (when you hit DELETE /api/admin/categories/1)

| Order | File | What runs |
|-------|------|-----------|
| 1 | `config/SecurityConfig.java` | Security filter chain, HTTP Basic, URL rules |
| 2 | `config/SecurityConfig.java` | `userDetailsService()` → InMemoryUserDetailsManager |
| 3 | `security/Role.java` | `Role.ADMIN.name()` when building admin user |
| 4 | `controller/CategoryController.java` | `@PreAuthorize` then `deleteCategory(1L)` |
| 5 | `sevice/CategoryService.java` | Interface for `deleteCategory` |
| 6 | `sevice/CategoryServiceImpl.java` | `deleteCategory` implementation |
| 7 | `repositories/CategoryRepositories.java` | `findById(1L)`, `delete(category)` (JPA) |
| 8 | `model/Category.java` | Entity used by JPA/Hibernate for table `categories` |

---

## Same flow for other APIs

- **GET /api/public/categories**  
  SecurityConfig (authenticated) → **CategoryController.getAllCategory()** → **CategoryServiceImpl.getAllCategory()** → **CategoryRepositories.findAll()** → H2 → return list.

- **POST /api/public/categories**  
  SecurityConfig → **CategoryController.createCategory()** → **CategoryServiceImpl.createCategory()** → **CategoryRepositories.save()** → H2 → 201.

- **PUT /api/public/categories/1**  
  SecurityConfig → **CategoryController.updateCategory()** → **CategoryServiceImpl.updateCategory()** → **CategoryRepositories.findById()** then **save()** → H2 → 200.

So for any API call, the flow is: **SecurityConfig** → **Controller** → **Service interface** → **ServiceImpl** → **Repository** → **Entity / H2**.
