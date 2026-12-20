# Architecture Rules — Lynx Backend

## 1. General principles

- Preserve the existing package structure and architectural conventions.
- Prefer small, incremental changes over broad refactoring.
- Before creating a new package, class, or abstraction, inspect the existing codebase for an established pattern.
- Do not introduce architectural patterns or additional layers without a clear need.
- Avoid duplicating business logic.

## 2. Package responsibilities

Respect the responsibilities of the existing packages:

- `config`: application configuration and bean definitions.
- `controller`: REST endpoints, request handling, and HTTP responses.
- `domain/dto`: data transfer objects used by the application.
- `domain/enums`: domain enumerations.
- `domain/event`: domain and integration event definitions.
- `domain/mapper`: object and DTO mapping.
- `domain/model`: entities and domain models.
- `repository`: database access and persistence operations.
- `service`: application services and business logic.
- `security`: authentication, authorization, and security configuration.
- `exception`: custom exceptions and centralized exception handling.
- `specification`: dynamic database query specifications.
- `notification`: notification functionality, including its application services, handlers, messaging, listeners, controllers, DTOs, and repositories.
- `storage`: file storage integrations and related validation.
- `utils`: reusable utilities and validation helpers.

Do not move existing classes between packages unless explicitly requested or necessary for the task.

## 3. Application flow

Follow the existing application flow whenever applicable:

`Controller → Service → Repository`

- Controllers should handle HTTP concerns, request validation, and response construction.
- Services should coordinate application operations and business rules.
- Repositories should handle persistence and database queries.
- Do not place business rules directly inside controllers.
- Avoid exposing JPA entities directly through REST endpoints.
- Use DTOs for request and response contracts.

This flow is a guideline, not a requirement to create unnecessary classes for simple operations.

## 4. Dependency direction

- Controllers may depend on services.
- Services may depend on repositories and other services when justified.
- Repositories should not depend on controllers or application services.
- Domain models should not depend on HTTP-specific classes.
- Avoid circular dependencies between packages.

## 5. Transactions

- Define transaction boundaries at the service layer when appropriate.
- Use `@Transactional` for operations that require transactional consistency.
- Use `@Transactional(readOnly = true)` for read-only operations when appropriate.
- Avoid unnecessarily long-running transactions.
- Be careful with lazy-loaded relationships and database access outside transaction boundaries.

## 6. Notification module

The `notification` package is a dedicated module with its own internal organization.

- Preserve its separation from the general application packages.
- Keep notification-specific handlers, services, repositories, DTOs, listeners, and messaging components within this module.
- Avoid placing notification-specific business logic in unrelated services.
- Preserve existing RabbitMQ event and consumer conventions.
- Do not introduce the Outbox Pattern or replace the existing messaging architecture unless explicitly requested.

## 7. Changes and refactoring

Before implementing changes:

1. Inspect the relevant controller, service, repository, DTO, and entity.
2. Identify existing conventions for similar functionality.
3. Reuse existing components when appropriate.
4. Implement the smallest change that solves the problem.
5. Avoid unrelated refactoring.

Do not create abstractions solely for hypothetical future requirements.