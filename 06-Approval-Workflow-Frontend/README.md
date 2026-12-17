# ApprovalFlow — React Frontend (Approval Workflow UI)

React frontend for the **Spring Boot Approval Workflow API** (`05-Springboot-Approval-Workflow-JWT`), built with **React 19**, **Vite 8**, **React Router 7**, and **Axios**.

Uses **HttpOnly JWT cookie authentication** (`accessToken`) with **CSRF protection** (`XSRF-TOKEN` cookie echoed in the `X-XSRF-TOKEN` header on state-changing requests).

## Features

- **Login & Registration** — Cookie-based login, user registration (`USER` role), and quick-fill buttons for sample accounts
- **Role-Based Dashboards** — Separate status counts and focus queues for `USER`, `REVIEWER`, and `ADMIN`
- **URL-Driven Request List** — Filter by status, priority, category, "Assigned to me" (`REVIEWER`), and creator/reviewer (`ADMIN`) with pagination stored in the URL query string
- **Create & Edit Drafts** — Client-side validation matching backend DTO constraints, plus server field error display
- **Request Detail & Workflow Actions** — Full request history timeline, SLA status badge, decision summary, and role/state-aware action buttons (`Submit`, `Approve`, `Reject`, `Escalate`, `Assign reviewer`, `Close`, `Archive`, `Delete`)
- **Admin User Management** — Paginated user directory with profile editing and account activation/deactivation

## Tech Stack

- **React 19** + **Vite 8**
- **React Router DOM 7**
- **Axios 1.x** (with `withCredentials: true`, `xsrfCookieName: 'XSRF-TOKEN'`, `xsrfHeaderName: 'X-XSRF-TOKEN'`)
- **Plain CSS** (`src/styles.css`, no external UI framework)

## Prerequisites

- **Node.js 20.19+** or **22.12+** (required by Vite 8)
- **Spring Boot Approval Workflow Backend** running on `http://localhost:8080` (with MongoDB / MongoDB Atlas and sample data imported)

## Getting Started

1. **Install dependencies:**
   ```bash
   npm install
   ```

2. **Start the development server:**
   ```bash
   npm run dev
   ```
   Open `http://localhost:5173`. Vite proxies all `/api/*` requests to `http://localhost:8080`, so cookies and CSRF tokens work as first-party cookies without extra CORS configuration.

3. **Backend on a different port?**
   - **Windows PowerShell:**
     ```powershell
     $env:API_TARGET="http://localhost:8081"; npm run dev
     ```
   - **macOS / Linux:**
     ```bash
     API_TARGET=http://localhost:8081 npm run dev
     ```

4. **Production build & preview:**
   ```bash
   npm run build
   npm run preview
   ```

## Routes & Screens

| Route | Role | Description |
|---|---|---|
| `/login` | Public | Sign in with HttpOnly cookie + sample account quick-fill |
| `/register` | Public | Register a new `USER` account |
| `/` | Any authenticated | Role-specific dashboard (counts + focus list) |
| `/requests` | Any authenticated | Filtered, paginated request list (URL-synced) |
| `/requests/new` | `USER` | Create a new `DRAFT` request |
| `/requests/:id` | Creator / `REVIEWER` / `ADMIN` | Request details, SLA, history, and workflow actions |
| `/requests/:id/edit` | `USER` (creator, `DRAFT` only) | Edit an existing draft request |
| `/admin/users` | `ADMIN` | Paginated user list, edit name/email, activate/deactivate |

## Sample Accounts

Every seeded account uses the password **`Password@123`**:

| Email | Name | Role | Status |
|---|---|---|---|
| `admin@approvalflow.test` | Priya | `ADMIN` | Active |
| `ravi.reviewer@approvalflow.test` | Ravi | `REVIEWER` | Active |
| `meena.reviewer@approvalflow.test` | Meena | `REVIEWER` | Active |
| `asha@approvalflow.test` | Asha | `USER` | Active |
| `karthik@approvalflow.test` | Karthik | `USER` | Active |
| `divya@approvalflow.test` | Divya | `USER` | Active |
| `suresh@approvalflow.test` | Suresh | `USER` | Inactive (`401` on login) |

## Project Structure

```text
approval-workflow-react/
├── index.html
├── package.json
├── vite.config.js          # /api proxy -> http://localhost:8080
└── src/
    ├── main.jsx            # App entry & providers (BrowserRouter, Toast, Auth)
    ├── App.jsx             # Route definitions & RequireAuth guards
    ├── styles.css          # Single stylesheet for the whole app
    ├── api/
    │   ├── client.js       # Axios instance, CSRF interceptor, ApiError, 401 handler
    │   └── endpoints.js    # Typed wrappers for every backend endpoint
    ├── auth/
    │   ├── AuthContext.jsx # Session state via /api/auth/csrf & /api/users/me
    │   └── RequireAuth.jsx # Route guard by login state & role
    ├── hooks/
    │   ├── useApi.js       # Data loading hook (data, error, loading, reload)
    │   └── useUrlFilters.js# URL query string filter state
    ├── utils/
    │   ├── format.js       # Status/priority/category constants & formatters
    │   └── permissions.js  # allowedActions() mirroring RequestService rules
    ├── components/         # Layout, Badges, Field, Modal, Toast, Pagination, Spinner, ErrorState
    └── pages/              # Login, Register, Dashboard, RequestList, RequestForm, RequestDetail, admin/Users, NotFound
```

## Troubleshooting

- **`ECONNREFUSED` / "Cannot reach the server":** Start the Spring Boot backend on port `8080` (or pass `API_TARGET`).
- **`403 Invalid or missing CSRF token`:** Ensure the backend is reachable at `/api/auth/csrf` and cookies are enabled for `localhost`.
- **Logged out on refresh:** Use the same host (`localhost:5173`, not `127.0.0.1:5173`) so cookies match the origin.
