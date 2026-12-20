# Database Rules — Lynx Backend

## 1. Database technologies

- The project uses PostgreSQL.
- Persistence is implemented with Spring Data JPA and Hibernate.
- Database schema changes are managed through Flyway.
- Follow the existing database organization and naming conventions.
- Do not assume the database structure: inspect the migrations and entities first.

## 2. Database schemas

The project currently organizes database objects into schemas such as:

- `seguranca`
- `organizacao`
- `academico`
- `configuracao`
- `evento`

Rules:

- Preserve the existing schema organization.
- Always verify the schema of a table before creating or modifying it.
- Avoid creating tables in the default `public` schema unless explicitly required.
- Use schema-qualified table names in native SQL when appropriate.
- Do not move tables between schemas without explicit authorization.

## 3. Flyway migrations

- All structural database changes must be versioned through Flyway migrations.
- Existing migrations are immutable.
- Never edit an already-applied migration to change database structure.
- Create a new migration for every new structural change.
- Follow the existing naming convention: `V{version}__{description}.sql`.
- Inspect the latest migration before choosing the next version.
- Keep migrations focused and explicit.
- Consider existing production data when writing migrations.
- Avoid destructive operations such as `DROP TABLE`, `DROP COLUMN`, or mass `DELETE` without explicit authorization.
- Do not assume that a migration is safe just because it works on an empty database.

## 4. SQL conventions

- Use clear and descriptive names for tables, columns, constraints, and indexes.
- Follow the existing naming conventions.
- Define appropriate primary keys, foreign keys, unique constraints, and nullability.
- Use appropriate PostgreSQL data types.
- Avoid unnecessary duplication of data.
- Use database constraints to protect important integrity rules.
- Avoid relying exclusively on application validation for critical data integrity.

## 5. JPA and Hibernate

- Keep entity mappings consistent with the database migrations.
- Explicitly define schema and table names when necessary.
- Verify relationship ownership and foreign key mappings.
- Prefer lazy loading for relationships unless there is a clear reason otherwise.
- Avoid unnecessary cascade operations.
- Be careful with `CascadeType.REMOVE` and `orphanRemoval`.
- Avoid changing fetch strategies without evaluating their impact.
- Do not introduce bidirectional relationships unless they are actually needed.

## 6. Queries and performance

- Inspect existing repository queries before creating new ones.
- Prefer Spring Data derived queries or JPQL when appropriate.
- Use native SQL when PostgreSQL-specific functionality or query complexity justifies it.
- Watch for N+1 queries.
- Use pagination for potentially large result sets.
- Avoid loading entire tables when only a subset of data is needed.
- Evaluate indexes based on actual query patterns.
- Do not create indexes indiscriminately.
- Consider the impact of indexes on write operations.

## 7. Security and data integrity

- Never concatenate untrusted input into SQL statements.
- Use parameterized queries.
- Preserve existing authorization and tenant/company isolation rules.
- Be especially careful with queries involving company-specific data.
- Never remove ownership or access restrictions when modifying repository queries.
- Avoid exposing sensitive information through database queries or logs.

## 8. Seed data

- Seed data is located in `src/main/resources/db/seed/seed.sql`.
- Inspect the existing seed strategy before modifying seed data.
- Do not use seed scripts as a substitute for schema migrations.
- Avoid inserting duplicate or environment-specific production data.

## 9. Before changing the database

1. Inspect the relevant entity.
2. Inspect its repository and related queries.
3. Inspect the corresponding Flyway migrations.
4. Identify foreign keys, constraints, and indexes.
5. Evaluate existing data and backward compatibility.
6. Explain potentially destructive changes before implementing them.

Never execute destructive database operations without explicit authorization.