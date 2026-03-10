# Complete Guide: @Entity vs @Bean vs @Autowired

## Table of Contents
1. [@Entity - Database Mapping](#entity---database-mapping)
2. [@Bean - Spring Container Management](#bean---spring-container-management)
3. [@Autowired - Dependency Injection](#autowired---dependency-injection)
4. [Quick Comparison Table](#quick-comparison-table)
5. [When to Use What](#when-to-use-what)

---

## @Entity - Database Mapping

### What is @Entity?
`@Entity` is a **JPA (Jakarta Persistence API) annotation** used to mark a Java class as a database table. It tells Hibernate/JPA: "This class represents a table in the database."

### When to Use @Entity?
✅ **Use @Entity when:**
- You want to map a Java class to a database table
- You need to store/retrieve data from a database
- You're using JPA/Hibernate for database operations
- The class represents data that needs persistence

### Where to Import @Entity?
```java
import jakarta.persistence.Entity;  // For Jakarta EE 9+ (Java 11+)
// OR
import javax.persistence.Entity;     // For older Java EE (deprecated)
```

### Example from Your Code:

**File: `Category.java`**
```java
package com.ecommerce.project.model;

import jakarta.persistence.Entity;        // ← Import here
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity(name = "categories")  // ← Use here: Maps to "categories" table
public class Category {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long categoryId;
    private String categoryName;
}
```

### What Happens with @Entity?
1. **Hibernate scans** your class during startup
2. **Creates a table** in database (if `spring.jpa.hibernate.ddl-auto=create` or `update`)
3. **Maps fields** to columns automatically
4. **Enables JPA operations** like `save()`, `findById()`, etc.

### Key Points:
- `@Entity` is **NOT a Spring annotation** - it's from JPA
- Used in **Model/Entity classes** (data classes)
- Usually placed in `model/` or `entity/` package
- Works with `@Id`, `@Column`, `@Table` annotations

---

## @Bean - Spring Container Management

### What is @Bean?
`@Bean` is a **Spring Framework annotation** used in **configuration classes** to create objects that Spring will manage. It tells Spring: "Create this object and put it in my container so others can use it."

### When to Use @Bean?
✅ **Use @Bean when:**
- You need to configure a third-party library (not your own class)
- You want custom object creation logic
- You need to configure something that Spring can't auto-detect
- You're creating a configuration class

### Where to Import @Bean?
```java
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
```

### Example (Not in Your Current Code, But Here's How It Would Look):

**Example Configuration Class:**
```java
package com.ecommerce.project.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration  // ← Tells Spring: "This class has configuration"
public class AppConfig {
    
    // Example: Creating a custom bean
    @Bean  // ← Tells Spring: "Create this object and manage it"
    public RestTemplate restTemplate() {
        RestTemplate restTemplate = new RestTemplate();
        // Custom configuration here
        return restTemplate;
    }
    
    // Example: Configuring a third-party library
    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return mapper;
    }
}
```

### What Happens with @Bean?
1. Spring **scans** `@Configuration` classes
2. **Executes** methods marked with `@Bean`
3. **Stores** the returned object in Spring container
4. **Makes it available** for `@Autowired` injection

### Key Points:
- `@Bean` is a **Spring annotation**
- Used in **@Configuration classes**
- Method returns the object to be managed
- Alternative to `@Component` for third-party classes

---

## @Autowired - Dependency Injection

### What is @Autowired?
`@Autowired` is a **Spring Framework annotation** that tells Spring: "I need this dependency, please inject it for me." Spring automatically finds and provides the required object.

### When to Use @Autowired?
✅ **Use @Autowired when:**
- You need to use a service, repository, or other Spring-managed component
- You want Spring to automatically provide dependencies
- You're in a class that Spring manages (`@Service`, `@Controller`, `@Component`, etc.)

### Where to Import @Autowired?
```java
import org.springframework.beans.factory.annotation.Autowired;
```

### Examples from Your Code:

**Example 1: Controller (CategoryController.java)**
```java
package com.ecommerce.project.controller;

import org.springframework.beans.factory.annotation.Autowired;  // ← Import here
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CategoryController {
    
    @Autowired  // ← Use here: Spring injects CategoryService
    private CategoryService categoryService;
    
    // Now you can use categoryService without creating it manually
}
```

**Example 2: Service (CategoryServiceImpl.java)**
```java
package com.ecommerce.project.sevice;

import org.springframework.beans.factory.annotation.Autowired;  // ← Import here
import org.springframework.stereotype.Service;

@Service
public class CategoryServiceImpl {
    
    @Autowired  // ← Use here: Spring injects CategoryRepositories
    private CategoryRepositories categoryRepositories;
    
    // Now you can use categoryRepositories without creating it manually
}
```

### What Happens with @Autowired?
1. Spring **scans** for classes with `@Service`, `@Repository`, `@Component`, etc.
2. **Creates instances** of these classes (singletons by default)
3. **Stores** them in Spring container
4. **Injects** them where `@Autowired` is used

### Key Points:
- `@Autowired` is a **Spring annotation**
- Used in **any Spring-managed class** (`@Service`, `@Controller`, `@Component`)
- Spring **automatically finds** and injects the dependency
- Can be used on **fields, constructors, or setter methods**

---

## Quick Comparison Table

| Feature | @Entity | @Bean | @Autowired |
|---------|---------|-------|------------|
| **Purpose** | Map class to database table | Create Spring-managed object | Inject dependencies |
| **Framework** | JPA (Jakarta Persistence) | Spring Framework | Spring Framework |
| **Used In** | Model/Entity classes | Configuration classes | Any Spring-managed class |
| **Import From** | `jakarta.persistence.Entity` | `org.springframework.context.annotation.Bean` | `org.springframework.beans.factory.annotation.Autowired` |
| **When to Use** | Database mapping | Custom object creation | Dependency injection |
| **Example Location** | `model/Category.java` | `config/AppConfig.java` | `controller/CategoryController.java` |

---

## When to Use What - Decision Tree

### Use @Entity when:
```
Need to store data in database?
    ↓ YES
Create a class with @Entity
    ↓
Add @Id for primary key
    ↓
Use with Repository to save/retrieve
```

**Example:**
```java
@Entity
public class Category {
    @Id
    private Long id;
    // ... fields
}
```

### Use @Bean when:
```
Need to configure third-party library?
    ↓ YES
Create @Configuration class
    ↓
Add @Bean method
    ↓
Return the configured object
```

**Example:**
```java
@Configuration
public class AppConfig {
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
```

### Use @Autowired when:
```
Need to use a service/repository?
    ↓ YES
Add @Autowired in your class
    ↓
Spring automatically provides it
```

**Example:**
```java
@Service
public class MyService {
    @Autowired
    private MyRepository repository;  // Spring provides this
}
```

---

## Real-World Examples from Your Project

### Example 1: Entity (Category.java)
```java
// ✅ This is an Entity - maps to database
@Entity(name = "categories")
public class Category {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long categoryId;
    private String categoryName;
}
```
**Why @Entity?** Because `Category` represents data that needs to be stored in a database table.

### Example 2: Autowired in Controller
```java
// ✅ This uses @Autowired - Spring injects the service
@RestController
public class CategoryController {
    @Autowired
    private CategoryService categoryService;  // Spring provides this
}
```
**Why @Autowired?** Because `CategoryService` is a Spring-managed bean, and we need Spring to inject it automatically.

### Example 3: Autowired in Service
```java
// ✅ This uses @Autowired - Spring injects the repository
@Service
public class CategoryServiceImpl {
    @Autowired
    private CategoryRepositories categoryRepositories;  // Spring provides this
}
```
**Why @Autowired?** Because `CategoryRepositories` is a Spring-managed bean (created by Spring Data JPA), and we need Spring to inject it.

### Example 4: When You Would Use @Bean
```java
// ✅ This would be a @Bean - configuring third-party library
@Configuration
public class AppConfig {
    @Bean
    public RestTemplate restTemplate() {
        RestTemplate template = new RestTemplate();
        // Custom configuration
        return template;
    }
}

// Then use it with @Autowired
@Service
public class ExternalApiService {
    @Autowired
    private RestTemplate restTemplate;  // Uses the @Bean above
}
```

---

## Common Patterns

### Pattern 1: Entity + Repository + Service + Controller
```
@Entity Category
    ↓ (used by)
@Repository CategoryRepositories
    ↓ (used by)
@Service CategoryServiceImpl
    ↓ (used by)
@RestController CategoryController
```

**Flow:**
1. `Category` is an `@Entity` (database table)
2. `CategoryRepositories` extends `JpaRepository` (Spring creates it automatically)
3. `CategoryServiceImpl` has `@Autowired CategoryRepositories` (Spring injects it)
4. `CategoryController` has `@Autowired CategoryService` (Spring injects it)

### Pattern 2: @Bean for Third-Party Configuration
```
@Configuration AppConfig
    ↓ (creates)
@Bean RestTemplate
    ↓ (injected into)
@Autowired in Service/Controller
```

---

## Summary

### @Entity
- **Purpose:** Database mapping
- **Use in:** Model classes
- **Import:** `jakarta.persistence.Entity`
- **Example:** `Category.java` - represents a database table

### @Bean
- **Purpose:** Create Spring-managed objects (especially third-party)
- **Use in:** `@Configuration` classes
- **Import:** `org.springframework.context.annotation.Bean`
- **Example:** Configuring `RestTemplate`, `ObjectMapper`, etc.

### @Autowired
- **Purpose:** Dependency injection
- **Use in:** Any Spring-managed class (`@Service`, `@Controller`, `@Component`)
- **Import:** `org.springframework.beans.factory.annotation.Autowired`
- **Example:** Injecting services, repositories, or other beans

---

## Quick Reference

```java
// ENTITY - Database mapping
import jakarta.persistence.Entity;
@Entity
public class Category { }

// BEAN - Custom object creation
import org.springframework.context.annotation.Bean;
@Configuration
public class Config {
    @Bean
    public MyObject myObject() { return new MyObject(); }
}

// AUTOWIRED - Dependency injection
import org.springframework.beans.factory.annotation.Autowired;
@Service
public class MyService {
    @Autowired
    private MyRepository repository;
}
```

---

## Important Notes

1. **@Entity is NOT Spring** - It's JPA/Jakarta Persistence
2. **@Bean is for configuration** - Usually for third-party libraries
3. **@Autowired is for injection** - Spring automatically provides dependencies
4. **You can combine them** - Use `@Autowired` to inject `@Bean` objects
5. **Spring scans automatically** - For `@Service`, `@Repository`, `@Controller`, `@Component`
6. **@Bean is manual** - You explicitly create the object
7. **@Autowired is automatic** - Spring finds and injects for you
