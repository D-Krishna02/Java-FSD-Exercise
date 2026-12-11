# Verification — no-auth

Checked on JDK 24 / Maven 3.10 / MongoDB local, with `sample-data` imported into a fresh database.

- `mvn clean package` succeeds; `mvn spring-boot:run` starts with no errors in the log.
- Only the `users` and `requests` collections exist; unique indexes on `users.email` and `requests.requestNo`.
- `POST /api/auth/login` does not exist (404). `GET /api/users` works without a header and never returns `passwordHash`.
- Missing `X-User-Id` → 400; unknown id → 404; inactive user (Suresh) → 403.
- Asha sees 5 requests, admin sees 12 (REQ-2026-000007 is soft-deleted).
- Create → update → submit → assign → approve → close → archive works; history = CREATED, SUBMITTED, ASSIGNED, APPROVED, CLOSED, ARCHIVED.
- Role and ownership rules: USER approve/assign → 403; another user's request → 403; approve DRAFT → 400; escalate before SLA → 400.
- Soft delete → 404 afterwards. Deactivated user → 403, reactivated → works again.
- Create user → 201; duplicate email → 400; bad enum → 400; `?status=FOO` → 400; unknown URL → 404.
- Swagger UI and `/v3/api-docs` load; every request endpoint shows the `X-User-Id` header parameter.
- A project built only from the code blocks of the HTML guide compiles and runs the guide's curl workflow.
