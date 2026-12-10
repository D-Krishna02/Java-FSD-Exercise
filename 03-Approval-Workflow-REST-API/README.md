# Approval Workflow REST API

Spring Boot + MongoDB REST API using two collections: **users** and **requests**.
Users create requests; reviewers/admins approve or reject them. SLA, decision and
history are embedded inside each request document.

- Java 21, Maven (wrapper included: `mvnw` / `mvnw.cmd`)
- Spring Boot 4.2 (Spring Web MVC, Spring Data MongoDB, Validation)
- Database: `approval_flow_db`

## Project structure

```
com.example.approvalflow
├── common/       ApiResponse, ApiErrorResponse, PageResponse
├── controller/   UserController, RequestController
├── dto/          request/response DTOs
├── enums/        Role, RequestStatus, RequestPriority, RequestCategory
├── exception/    custom exceptions, GlobalExceptionHandler
├── model/        User, ApprovalRequest (+ embedded types)
├── repository/   UserRepository, RequestRepository
└── service/      UserService, RequestService, RequestNumberService
```

## 1. Import the sample data

Put `users.json` and `requests.json` in the current folder, then run:

```
mongoimport --uri="mongodb://localhost:27017/approval_flow_db" --collection=users --jsonArray --file=users.json
mongoimport --uri="mongodb://localhost:27017/approval_flow_db" --collection=requests --jsonArray --file=requests.json
```

(or MongoDB Compass → `approval_flow_db` → Add Data → Import JSON). Keep the
Extended JSON `{"$oid": ...}` / `{"$date": ...}` values intact.

## 2. Configure and run

`src/main/resources/application.properties` connects to
`mongodb://localhost:27017/approval_flow_db` by default. For Atlas, set the
`MONGODB_URI` environment variable instead of committing credentials.

> Spring Boot 4 uses `spring.mongodb.uri` for the connection string
> (Spring Boot 3 used `spring.data.mongodb.uri`).

`JAVA_HOME` must point to a JDK 21:

```
# Windows (PowerShell)
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
.\mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

The API runs on `http://localhost:8080`.

## 3. API

All successful responses use `ApiResponse`:
`{ "success": true, "message": "...", "data": ..., "timestamp": "..." }`

All errors use `ApiErrorResponse`:
`{ "success": false, "message": "...", "status": 404, "path": "...", "timestamp": "...", "fieldErrors": {} }`

### Users

| Method | Endpoint | Body | Purpose |
|---|---|---|---|
| GET | `/api/users` | | List users (passwordHash never returned) |
| GET | `/api/users/{id}` | | Fetch a user |
| PATCH | `/api/users/{id}/active` | `{"active": false}` | Activate / deactivate |

### Requests

| Method | Endpoint | Body | Purpose |
|---|---|---|---|
| POST | `/api/requests` | CreateRequestDto | Create (DRAFT) |
| GET | `/api/requests?status=&category=&priority=&page=0&size=10` | | List / filter / paginate (soft-deleted excluded) |
| GET | `/api/requests/{id}` | | Fetch details |
| GET | `/api/requests/by-user/{userId}` | | A user's requests (soft-deleted excluded) |
| POST | `/api/requests/{id}/submit` | `{"reviewerUserId": "..."}` | DRAFT → PENDING, assigns reviewer and SLA |
| POST | `/api/requests/{id}/approve` | `{"reviewerUserId": "...", "reason": "..."}` | PENDING/ESCALATED → APPROVED |
| POST | `/api/requests/{id}/reject` | `{"reviewerUserId": "...", "reason": "..."}` | PENDING/ESCALATED → REJECTED (reason required) |
| POST | `/api/requests/{id}/escalate` | | PENDING → ESCALATED, only after SLA due time |
| POST | `/api/requests/{id}/close` | `{"userId": "...", "remarks": "..."}` | APPROVED/REJECTED → CLOSED |
| POST | `/api/requests/{id}/archive` | `{"userId": "...", "remarks": "..."}` | Archive a CLOSED request |
| DELETE | `/api/requests/{id}` | `{"userId": "...", "remarks": "..."}` | Soft delete (sets `deleted`, `deletedAt`) |

Create request example:

```json
{
  "title": "New monitor for design team",
  "description": "A 27-inch monitor for the design workstation.",
  "category": "IT",
  "priority": "MEDIUM",
  "createdByUserId": "6744b0a1f1a2b3c4d5e6f004"
}
```

### HTTP status codes

| Status | When |
|---|---|
| 200 / 201 | Success / request created |
| 400 | Validation error, invalid enum or JSON, inactive user, business rule violated |
| 403 | User's role is not allowed to approve/reject |
| 404 | User or request not found |
| 409 | Action not allowed from the current status; duplicate unique value |
| 500 | Unexpected error (details are logged, not returned) |

## Workflow rules

- **Create:** creator must exist and be active; status DRAFT; `CREATED` history entry.
- **Submit:** only from DRAFT; the reviewer must be active with role REVIEWER or ADMIN;
  sets `submittedAt`, `assignedReviewer` and `sla.dueAt` (now + `approval.sla.hours`, default 48).
- **Approve / Reject:** only from PENDING or ESCALATED; the acting user must be active
  with role REVIEWER or ADMIN; fills `decision` and adds a history entry.
- **Escalate:** only from PENDING once `sla.dueAt` has passed; sets `sla.breached`,
  `sla.breachedAt` and `escalatedAt`.
- **Close / Archive / Delete:** update the status, timestamps and flags. Delete is a soft
  delete; documents are never physically removed.
- Every action adds an entry to the embedded `history` and increments `version`.

### Request numbers

The format is `REQ-YYYY-NNNNNN`. The next number is the highest existing number for the
year + 1, protected by a **unique index on `requestNo`**. If two requests pick the same
number at the same time, MongoDB rejects one and the service retries with a new number.
No third (counter) collection is used, and `count()+1` is not used.

### activeRequestCount

`users.activeRequestCount` = the number of the user's non-deleted requests in PENDING or
ESCALATED. It is recalculated from the requests collection after each change rather than
incremented/decremented, so it cannot drift if one of the two writes fails (no
multi-document transaction required).
