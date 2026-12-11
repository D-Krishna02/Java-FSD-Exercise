# Approval Workflow API — httponly-cookie-csrf

Spring Boot 3.5.7 · Java 21 · MongoDB · Spring Security · JJWT 0.12.6 · springdoc OpenAPI.

**Authentication:** `POST /api/auth/login` puts the JWT in an **HttpOnly cookie** named `accessToken`.
JavaScript cannot read it and the browser sends it automatically. Because cookies are sent automatically,
**CSRF protection is on**: the server issues a readable `XSRF-TOKEN` cookie, and every
POST / PUT / PATCH / DELETE must send the same value in the `X-XSRF-TOKEN` header.

MongoDB uses **only two collections**: `users` and `requests`. SLA, decision, user snapshots and history are embedded inside each request document.

## Run

Requires JDK 21+, Maven 3.9+, and Docker (or a local MongoDB on port 27017).

```bash
docker compose up -d                       # skip if MongoDB is already running

# import the sample data once into an empty approval_flow_db
mongoimport --uri="mongodb://localhost:27017/approval_flow_db" --collection=users    --jsonArray --file=sample-data/users.json
mongoimport --uri="mongodb://localhost:27017/approval_flow_db" --collection=requests --jsonArray --file=sample-data/requests.json

mvn spring-boot:run
```

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

`COOKIE_SECURE=false` (the default) is for local `http://localhost` only. Set `COOKIE_SECURE=true` behind HTTPS.
For real deployments set a strong secret: `export JWT_SECRET="$(openssl rand -base64 48)"`.

## Sample logins

Every seeded user in `sample-data/users.json` has the password **`Password@123`**.

| Email | Role | Active |
|---|---|---|
| admin@approvalflow.test | ADMIN | yes |
| ravi.reviewer@approvalflow.test | REVIEWER | yes |
| meena.reviewer@approvalflow.test | REVIEWER | yes |
| asha@approvalflow.test | USER | yes |
| karthik@approvalflow.test | USER | yes |
| divya@approvalflow.test | USER | yes |
| suresh@approvalflow.test | USER | **no** (login returns 401) |

## Swagger UI
Swagger is configured with `springdoc.swagger-ui.csrf.enabled=true`, so it reads the `XSRF-TOKEN` cookie and sends
`X-XSRF-TOKEN` for you. Open Swagger UI, run `POST /api/auth/login`, then call any endpoint. No Authorize step is needed.

## Quick test (curl)

```bash
# 1. get a CSRF token (sets the XSRF-TOKEN cookie in cookies.txt)
curl -s -c cookies.txt localhost:8080/api/auth/csrf
XSRF=$(grep XSRF-TOKEN cookies.txt | awk '{print $7}')

# 2. login: the JWT arrives as the HttpOnly accessToken cookie
curl -s -b cookies.txt -c cookies.txt -X POST localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $XSRF" \
  -d '{"email":"asha@approvalflow.test","password":"Password@123"}'

# 3. GET needs only the cookie; POST/PUT/PATCH/DELETE also need the header
curl -s -b cookies.txt localhost:8080/api/requests
curl -s -b cookies.txt -X POST localhost:8080/api/requests \
  -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $XSRF" \
  -d '{"title":"New laptop","description":"Laptop for new joiner","category":"IT","priority":"HIGH"}'

# 4. logout clears the cookie
curl -s -b cookies.txt -c cookies.txt -X POST localhost:8080/api/auth/logout -H "X-XSRF-TOKEN: $XSRF"
```

## Endpoints

| Method | Endpoint | Who | Purpose |
|---|---|---|---|
| GET | `/api/auth/csrf` | public | Issue CSRF token + XSRF-TOKEN cookie |
| POST | `/api/auth/register` | public (CSRF header) | Register a USER |
| POST | `/api/auth/login` | public (CSRF header) | Login, sets HttpOnly cookie |
| POST | `/api/auth/logout` | logged in (CSRF header) | Clears the cookie |
| GET | `/api/users/me` | any logged-in user | Own profile |
| GET | `/api/users` | ADMIN | Paginated users |
| GET | `/api/users/{id}` | ADMIN | One user |
| PUT | `/api/users/{id}` | ADMIN | Update name/email |
| PATCH | `/api/users/{id}/active` | ADMIN | Activate/deactivate |
| POST | `/api/requests` | any | Create DRAFT request |
| GET | `/api/requests` | any (USER sees own only) | Filter + paginate |
| GET | `/api/requests/by-user/{userId}` | own id, or REVIEWER/ADMIN | Requests by creator |
| GET | `/api/requests/{id}` | creator, REVIEWER, ADMIN | Get one |
| PUT | `/api/requests/{id}` | creator | Update DRAFT |
| POST | `/api/requests/{id}/submit` | creator | DRAFT → PENDING |
| PATCH | `/api/requests/{id}/assign/{reviewerId}` | ADMIN | Assign reviewer |
| POST | `/api/requests/{id}/approve` | REVIEWER/ADMIN | PENDING/ESCALATED → APPROVED |
| POST | `/api/requests/{id}/reject` | REVIEWER/ADMIN | PENDING/ESCALATED → REJECTED |
| POST | `/api/requests/{id}/escalate` | REVIEWER/ADMIN | PENDING → ESCALATED after SLA due date |
| POST | `/api/requests/{id}/close` | ADMIN | APPROVED/REJECTED → CLOSED |
| POST | `/api/requests/{id}/archive` | ADMIN | Archive CLOSED |
| DELETE | `/api/requests/{id}` | creator or ADMIN | Soft-delete DRAFT |

## HTTP status codes
`400` validation / invalid state · `401` missing or expired cookie, or wrong login · `403` wrong role, not the owner, **or missing/wrong `X-XSRF-TOKEN`** · `404` not found · `409` duplicate unique value.

## Design notes
- `User` → `users`, `ApprovalRequest` → `requests`. Enums are stored as their names; `Instant` maps to BSON Date.
- `createdBy.userId`, `assignedReviewer.userId` and actor ids are stored as ObjectId (same as the sample data) via `@Field(targetType = FieldType.OBJECT_ID)`.
- `passwordHash` never appears in a response DTO, and the JWT never appears in a response body.
- The CSRF token is not the JWT. It is readable on purpose; the `accessToken` cookie stays HttpOnly.
- Logout clears the browser cookie. A copied JWT stays valid until it expires (no revocation list).
- List filtering/pagination is done in memory for readability; use `MongoTemplate` queries for large data.

## Layers
`controller` → `service` → `repository` → MongoDB. `dto` = API contracts, `mapper` = model → DTO, `security` = principal/JWT/cookie filter/CSRF/config, `exception` = global error mapping, `model` = the two documents and their embedded types.
