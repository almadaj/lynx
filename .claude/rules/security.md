# Security Rules — Lynx Backend

## 1. General principles

- Security must be considered in every backend implementation.
- Never weaken existing authentication or authorization rules to make a feature work.
- Follow the existing Spring Security configuration.
- Do not introduce alternative authentication mechanisms without explicit approval.
- Prefer secure defaults and the principle of least privilege.
- Never expose credentials, tokens, secrets, or sensitive user information in logs or API responses.

## 2. Authentication

- The application uses Spring Security and JWT-based authentication.
- Access and refresh tokens are stored in HttpOnly cookies.
- Preserve the existing authentication and refresh-token flow.
- Do not move tokens to local storage or session storage.
- Do not expose JWTs in response bodies unless explicitly required by an established flow.
- Preserve cookie security attributes, including `HttpOnly`, `Secure`, `SameSite`, path, and expiration settings.
- Do not change token expiration or signing configuration without understanding the impact.
- Never hardcode signing secrets or credentials.

## 3. Authorization and roles

The application has the following roles:

- `STUDENT`
- `TEACHER`
- `HEADTEACHER`
- `PRINCIPAL`
- `ADMIN`

Rules:

- Preserve the existing role model.
- Use the project's existing permission and authorization mechanisms, including `hasPermission` where applicable.
- Do not replace permission checks with simple role comparisons without evaluating the existing authorization model.
- Enforce authorization on the backend, even when the frontend already hides or disables an action.
- Apply the principle of least privilege.
- Do not grant additional permissions as a workaround for authorization problems.
- Verify that users can only perform actions permitted by their role and context.

## 4. User and institution isolation

- The application manages users associated with institutions.
- Never assume that an authenticated user is authorized to access every institution or its data.
- Validate the relationship between the authenticated user and the requested institution.
- Do not trust `userId`, `companyId`, or other ownership identifiers received from the client.
- Derive the authenticated user's identity from the security context whenever appropriate.
- Verify ownership and institutional access in service-layer operations.
- Preserve existing restrictions on user and institution associations.
- Pay special attention to repository queries that retrieve institution-specific data.

## 5. JWT and refresh tokens

- Preserve existing JWT validation and token lifecycle behavior.
- Validate token signature, expiration, and expected claims.
- Do not accept expired or malformed tokens.
- Preserve the existing logout and refresh-token invalidation behavior.
- Avoid logging complete tokens or cookie values.
- Do not expose internal token implementation details through error responses.

## 6. Passwords and credentials

- Never store passwords in plain text.
- Reuse the existing password encoder.
- Never return password hashes in DTOs or API responses.
- Do not log passwords, tokens, API keys, or other credentials.
- Use environment variables or the existing configuration mechanism for secrets.
- Never commit real credentials or `.env` files.

## 7. API security

- Validate all incoming data.
- Protect endpoints according to their required permissions.
- Do not rely on frontend validation for security.
- Avoid exposing internal exception messages, stack traces, or sensitive database information.
- Preserve existing CORS and CSRF configuration unless a change is explicitly required and its impact is understood.
- Evaluate potential IDOR vulnerabilities whenever an endpoint receives resource identifiers.

## 8. Security changes

Before modifying security-related code:

1. Inspect the existing Spring Security configuration.
2. Understand the authentication and authorization flow.
3. Identify the affected roles and permissions.
4. Verify institution-level access restrictions.
5. Evaluate the impact on existing authenticated sessions and clients.
6. Add or update tests for the affected security behavior.

Never disable authentication, authorization, CSRF, or other security controls merely to make a test or feature work.