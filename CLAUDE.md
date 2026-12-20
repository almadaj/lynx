
# Lynx Backend

## Project Overview

Lynx is an educational platform focused on language proficiency exams and institutional management.

The backend provides REST APIs, business rules, authentication, authorization, persistence, notifications and integrations with external services.

The application supports different user roles, including:

- STUDENT
- TEACHER
- HEADTEACHER
- PRINCIPAL
- ADMIN

## Technology Stack

- Java 21
- Spring Boot 4.0.2
- Maven
- Spring Data JPA
- Hibernate
- PostgreSQL
- Flyway
- Spring Security
- JWT (JJWT)
- RabbitMQ
- Spring WebMVC
- Jakarta Validation
- SpringDoc OpenAPI
- AWS SDK for S3
- Jackson 3
- Lombok
- ModelMapper

## Project Structure

Base package:

`com.schoolar.lynx`

### Main packages

- `config/`: application configuration and Spring beans.
- `controller/`: REST controllers and HTTP endpoints.
- `domain/dto/`: request and response DTOs.
- `domain/enums/`: domain enumerations.
- `domain/event/`: domain events.
- `domain/mapper/`: object mapping.
- `domain/model/`: JPA entities and domain models.
- `repository/`: Spring Data repositories.
- `service/`: application services and business logic.
- `security/`: authentication and authorization.
- `notification/`: notification module, event handlers, messaging and SSE-related functionality.
- `storage/`: file storage integrations and validation.
- `specification/`: dynamic database query specifications.
- `exception/`: application exception handling.
- `utils/`: reusable utilities and validation helpers.

### Resources

- `src/main/resources/application.properties`: application configuration.
- `src/main/resources/db/migration/`: Flyway database migrations.
- `src/main/resources/db/seed/`: database seed data.

## Architecture Guidelines

- Preserve the existing package organization.
- Do not introduce a new architectural pattern without a concrete reason.
- Keep business rules out of controllers.
- Keep persistence logic inside repositories.
- Use DTOs to define API request and response contracts.
- Avoid exposing JPA entities directly through REST endpoints.
- Prefer constructor injection.
- Use transactions at appropriate service boundaries.
- Avoid unnecessary coupling between modules.
- Follow existing patterns before introducing new abstractions.

## Database Guidelines

- PostgreSQL is the primary database.
- Flyway manages database schema migrations.
- Never modify an already-applied migration.
- Create a new migration for schema changes.
- Keep entity mappings consistent with the database schema.
- Pay attention to transaction boundaries and lazy-loaded relationships.
- Avoid unnecessary database queries and N+1 problems.
- If necessary for system works, some entities may need add in seed file

## Security Guidelines

- Authentication and authorization are handled through Spring Security.
- JWT is used for authentication.
- Access and refresh tokens are handled through HttpOnly cookies.
- Respect existing role-based authorization rules.
- Never expose passwords, tokens or sensitive information in logs or API responses.
- Passwords must always be encoded using the configured PasswordEncoder.
- Never trust user identifiers or authorization information supplied directly by the client.

## Messaging and Notifications

- RabbitMQ is used for asynchronous event processing.
- The current messaging infrastructure uses the `lynx.study.queue` queue.
- Events are published through producers and processed by consumers and handlers.
- Notification persistence and user delivery are handled by the notification module.
- Application events are used for internal notification propagation, including real-time delivery.
- Preserve existing event contracts and message routing.

Do not introduce an Outbox implementation unless explicitly requested.

## External Integrations

- AWS S3 is used for object storage.
- External AI integrations must follow the existing integration patterns.
- Avoid coupling business rules directly to external providers.

## Development Conventions

- Use Java 21 features when they improve clarity.
- Prefer meaningful names for classes, methods and variables.
- Keep methods focused and reasonably small.
- Avoid unnecessary abstractions.
- Avoid duplicated business logic.
- Prefer explicit and readable code over clever implementations.
- Use Lombok consistently with existing project patterns.
- Follow existing exception-handling conventions.

## Testing

- Inspect existing tests before modifying services or business rules.
- Add tests for new business rules.
- Test success scenarios, validation failures and exceptional cases.
- Use the testing patterns already established in the project.
- Do not claim tests passed unless they were actually executed.

## Working Rules

Before making changes:

1. Inspect the relevant classes and their dependencies.
2. Understand the existing implementation.
3. Identify the smallest change that solves the problem.
4. Preserve existing behavior unless explicitly requested otherwise.
5. Explain relevant architectural decisions.

Never perform large refactors without explicit approval.

Never modify unrelated files.

Never change frontend code when working on the backend unless explicitly requested.

Never install dependencies without discussing the reason first.

When requirements are unclear, ask before making assumptions.
