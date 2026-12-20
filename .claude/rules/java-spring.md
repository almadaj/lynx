# Java & Spring Boot Rules — Lynx Backend

## 1. Java version and framework

- The project uses Java 21.
- The project uses Spring Boot 4.0.2.
- Use language features compatible with Java 21.
- Follow Spring Boot 4 conventions and APIs.
- Do not introduce deprecated APIs when modern alternatives are available.

## 2. Code style

- Keep code readable, explicit, and consistent with existing classes.
- Use meaningful names for classes, methods, variables, and parameters.
- Prefer focused methods with a single responsibility.
- Avoid unnecessary abstractions, inheritance, and design patterns.
- Avoid premature optimization.
- Do not add comments that simply repeat what the code already expresses.

## 3. Dependency injection

- Prefer constructor injection.
- Avoid field injection with `@Autowired`.
- Follow the dependency injection style already established in the project.
- Use Lombok only when it improves readability and is consistent with nearby code.

## 4. Controllers

- Keep controllers focused on HTTP responsibilities.
- Use appropriate HTTP methods and status codes.
- Validate incoming request data.
- Delegate business operations to services.
- Use DTOs instead of exposing persistence entities.
- Follow existing endpoint naming and response conventions.

## 5. Services

- Keep business rules in the service layer.
- Reuse existing services when appropriate.
- Avoid duplicating validation and business logic.
- Use transactions where required.
- Do not make services responsible for unrelated application concerns.

## 6. DTOs and mapping

- Use DTOs to define API request and response contracts.
- Follow the existing DTO naming conventions.
- Use the project's existing mapping approach.
- Avoid exposing internal entity relationships unnecessarily.
- Do not introduce another mapping library without discussion.

## 7. Entities and JPA

- Follow existing entity mapping conventions.
- Use explicit relationship mappings.
- Be careful with `FetchType.LAZY` and `FetchType.EAGER`.
- Avoid unnecessary eager loading.
- Consider N+1 queries when accessing entity relationships.
- Do not serialize JPA entities directly in REST responses.
- Avoid changing database mappings without evaluating their impact on existing data.

## 8. Validation and exceptions

- Use Jakarta Bean Validation where appropriate.
- Reuse existing validation mechanisms.
- Follow the project's exception handling conventions.
- Prefer meaningful domain-specific exceptions over generic exceptions.
- Do not silently swallow exceptions.
- Preserve useful error information without exposing sensitive internal details.

## 9. Jackson

- This project uses Spring Boot 4 and Jackson 3.
- Follow the existing Jackson 3 imports and conventions.
- The project uses the `tools.jackson.*` namespace.
- Do not replace Jackson 3 imports with `com.fasterxml.jackson.*` without a specific compatibility reason.
- Reuse the configured `ObjectMapper` instead of creating unnecessary instances.

## 10. Lombok

- Lombok is available in the project.
- Follow existing usage patterns.
- Avoid `@Data` on JPA entities unless its implications have been evaluated.
- Be careful with generated `equals`, `hashCode`, and `toString` methods involving entity relationships.
- Do not add Lombok annotations simply to reduce a few lines of code.

## 11. General implementation workflow

Before implementing a feature:

1. Inspect similar implementations in the codebase.
2. Understand the relevant entities, DTOs, repositories, and services.
3. Identify validation and exception conventions.
4. Implement only what the requirement needs.
5. Review the resulting code for consistency with existing patterns.

Do not modify unrelated classes or introduce new dependencies without discussing the reason first.
