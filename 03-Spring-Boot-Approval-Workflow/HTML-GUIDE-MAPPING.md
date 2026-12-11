# HTML guide → project files

Guide: `../springboot-approval-workflow-two-collections-guide-no-auth.html`. Every code block in the guide is the complete file from this project. Copy it to the path shown in the code block title.

| Guide step | Files |
|---|---|
| 02 Project setup | `pom.xml`, `src/main/resources/application.properties`, `docker-compose.yml`, `.gitignore`, `ApprovalWorkflowApplication.java` |
| 04 Enums | `model/enums/Role`, `RequestStatus`, `RequestPriority`, `RequestCategory` |
| 05 User model | `model/User.java` (collection `users`) |
| 06 Request model | `model/ApprovalRequest.java` (collection `requests` + embedded nested classes) |
| 07 DTOs | `dto/user/*` (including `CreateUserRequestDto`), `dto/request/*` |
| 08 Common layer | `dto/common/ApiResponse`, `ApiErrorResponse`, `PageResponseDto` |
| 09 Exceptions | `exception/*` |
| 10 Repositories | `repository/UserRepository`, `RequestRepository` |
| 11 Mapper | `mapper/DtoMapper.java` |
| 12 Acting user | no files: explains the `X-User-Id` header |
| 13 Services | `service/RequestNumberService`, `UserService`, `RequestService` |
| 14 Controllers | `controller/UserController`, `RequestController` |
| 15–16 Run and test | `sample-data/*.json`, README commands |

## Differences from standard-jwt
- No `security`, `config` or `dto/auth` package; no `AuthService` or `AuthController`.
- `pom.xml` has no Spring Security or JJWT dependency; `application.properties` has no JWT settings.
- `RequestController` reads `@RequestHeader("X-User-Id")` instead of `@AuthenticationPrincipal UserPrincipal`; `RequestService` takes that id as `actingUserId`.
- `UserController` is open (no `@PreAuthorize`) and adds `POST /api/users`.
- `GlobalExceptionHandler` has no security handlers and adds `MissingRequestHeaderException` → 400.
