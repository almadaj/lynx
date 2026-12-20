# Testing Rules — Lynx Backend

## 1. General principles

- Tests are part of the implementation, not an optional final step.
- Prefer testing observable behavior rather than internal implementation details.
- Write tests that verify business rules, expected results, and important edge cases.
- Keep tests independent and deterministic.
- Avoid tests that depend on execution order or external services.
- Do not modify or remove existing tests just to make a build pass.

## 2. Existing testing stack

The project uses:

- JUnit 5
- Mockito
- Spring Boot Test
- Spring Security Test
- Spring MVC Test

Follow the existing testing conventions and dependencies.

Do not introduce another testing framework without discussing the reason.

## 3. Test organization

Tests are located under:

`src/test/java/com/schoolar/lynx`

Follow the existing package structure when adding tests.

Current service tests include:

- `CompanyCurriculumServiceTest`
- `CompanyServiceTest`
- `QuestionServiceTest`
- `UserServiceTest`

Inspect these tests before creating new ones to understand