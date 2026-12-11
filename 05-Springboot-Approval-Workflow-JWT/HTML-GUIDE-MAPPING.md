# HTML guide → project files

Every code block in the guide is the complete file from this project. Copy it to the path shown in the code block title.

| Guide step | Files |
|---|---|
| 02 Project setup | `pom.xml`, `src/main/resources/application.properties`, `docker-compose.yml`, `.gitignore`, `ApprovalWorkflowApplication.java` |
| 04 Enums | `model/enums/Role`, `RequestStatus`, `RequestPriority`, `RequestCategory` |
| 05 User model | `model/User.java` (collection `users`) |
| 06 Request model | `model/ApprovalRequest.java` (collection `requests` + embedded nested classes) |
| 07 DTOs | `dto/auth/*`, `dto/user/*`, `dto/request/*` |
| 08 Common layer | `dto/common/ApiResponse`, `ApiErrorResponse`, `PageResponseDto` |
| 09 Exceptions | `exception/*` |
| 10 Repositories | `repository/UserRepository`, `RequestRepository` |
| 11 Mapper | `mapper/DtoMapper.java` |
| 12 Security | `security/UserPrincipal`, `CustomUserDetailsService`, `JwtService`, `JwtAuthenticationFilter` (reads the `accessToken` cookie), `CsrfCookieFilter`, `SecurityConfig` (CookieCsrfTokenRepository), `config/OpenApiConfig` (csrfToken header) |
| 13 Services | `service/AuthService`, `RequestNumberService`, `UserService`, `RequestService` |
| 14 Controllers | `controller/AuthController`, `UserController`, `RequestController` |
| 15–16 Run and test | `sample-data/*.json`, README commands |

## Implementation boundaries
- Only two root collections: `users` and `requests`. SLA, decision, snapshots and history are embedded.
- Creator and reviewer identity come from the logged-in principal, never from the request body.
- Request numbers use year + UUID with a unique index, not a counter collection.
- All lifecycle rules (submit, assign, approve, reject, escalate, close, archive, soft delete) live in `RequestService`; controllers only bind HTTP input.
- List filtering and pagination run in memory for readability. Use `MongoTemplate` queries for production-sized data.
- `activeRequestCount` is stored and returned but not recalculated by lifecycle actions.
