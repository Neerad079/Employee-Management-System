# Orbit · Employee Lifecycle Portal

> Formerly “HR Portal”. Renamed because the portal serves **employees and the People Team (HR)** equally, from onboarding to offboarding. The display name is configurable via `APP_BRAND_NAME`.

A full-stack **Spring Boot 4** + **Java 21** + **Thymeleaf** + **MySQL 8 / Flyway** employee lifecycle portal covering the complete employee lifecycle from **onboarding** to **offboarding**, with **session-based role security** (`HR` and `EMPLOYEE`), **leave management**, **dashboards**, an **audit log**, and **optional email notifications**.

> Interactive walkthrough of every phase (0-8), including the Phase 7 revamp, the Phase 8 time-card redesign with its QA results, a split-login demo and a timesheet simulator: open [`docs/portal-walkthrough.html`](docs/portal-walkthrough.html) in any browser.

---

## Table of Contents

- [Architecture & Key Features](#architecture--key-features)
- [Roles & Lifecycle Flows](#roles--lifecycle-flows)
- [Database Schema & ER Diagram (Flyway V1–V7)](#database-schema--er-diagram-flyway-v1v7)
- [Package Structure](#package-structure)
- [Prerequisites & Local Setup](#prerequisites--local-setup)
- [Environment Variables & First HR Account](#environment-variables--first-hr-account)
- [How to Run](#how-to-run)
- [UI Routes & REST API Endpoints](#ui-routes--rest-api-endpoints)
- [Testing REST APIs with HTTP Basic & CSRF](#testing-rest-apis-with-http-basic--csrf)
- [Automated Tests](#automated-tests)

---

## Architecture & Key Features

- **Server-Side Session Authentication (Spring Security):** Form login (`/login`), BCrypt password hashing, `HttpSession` + `SessionRegistryImpl` (`maximumSessions(1)`), session fixation migration, forced first-login password reset (`MustChangePasswordFilter`), and immediate active-session expiration on exit.
- **Role-Based Access Control:** URL rules in `SecurityConfig` plus `@EnableMethodSecurity` (`@PreAuthorize`) on services. Employee self-service always derives identity from `CurrentUserService` (never client-supplied IDs).
- **Schema Governance via Flyway (`ddl-auto: validate`):** Versioned migrations `V1`–`V7` own all tables and constraints; Hibernate strictly validates entities on startup.
- **Strict Domain Modeling:** Enum state machines (`EmployeeStatus`, `LeaveStatus`, `SeparationStatus`, `TaskStatus`), `BigDecimal` salaries, `LocalDate` dates, immutable Java `record` DTOs, and soft exit (`EXITED` retained read-only, never hard-deleted).
- **Dual Exception Handling:** `GlobalExceptionHandler` (`@RestControllerAdvice` scoped to `@RestController`) returns JSON `ApiErrorResponse` (`400`, `401`, `403`, `404`, `409`, `422`), while `UiExceptionHandler` renders styled Thymeleaf error views for `@Controller` pages.
- **Audit Trail & Optional Email:** `AuditService` + `AuthAuditListener` persist login events, password changes, employee lifecycle transitions, leave approvals/rejections/cancellations, balance updates, onboarding completion, and separation decisions to `audit_log`. `EmailNotificationService` is disabled by default (`app.mail.enabled=false`) and catches `MailException` so SMTP outages never roll back business transactions.
- **Weekly Timesheets (Phase 7):** Employees log date, project, hours (quarter-hour steps, max 24h/day, no future dates), work location (`ON_SITE` / `WFH`) and billing type (`MONETIZED` / `NON_MONETIZED`), then submit the week (`DRAFT → SUBMITTED → APPROVED`, or `REJECTED` with a required comment and resubmission). HR gets a weekly roll-up per employee, a review screen, monthly hours on each profile, and a payroll **CSV export**. Projects (charge codes) are HR-managed.
- **Orbit UI (Phases 7-8):** A "time card" design system in `static/css/style.css`:
  - graphite on steel with one signal-yellow accent;
  - Bricolage Grotesque for titles and hour figures, Geist for interface text, Phosphor icons;
  - a grouped sidebar shell (`fragments/navbar.html`) and a split HR/Employee sign-in;
  - action-first dashboards, a shared weekly time-card component (`fragments/timecard.html`), and a name + status employee directory.
- **Dark mode:** Follows the system setting by default; the sidebar and sign-in page have a toggle (System, Light, Dark) saved in the browser. `fragments/head.html` applies the saved theme before the first paint, so there is no light flash.
- **Sign-in usability:** Every password field has a show/hide button (accessible `aria-pressed` toggle) and a Caps Lock warning, implemented in `static/js/orbit.js`.
- **Friendly errors:** Unknown pages and hand-edited links (for example `?week=abc`) render a styled 404/400 page instead of a stack trace; API calls get JSON `400` responses.

---

## Roles & Lifecycle Flows

### Roles

| Role | Access Scope | Landing Page (`GET /dashboard`) |
| :--- | :--- | :--- |
| `HR` | Dashboards (`/ui/hr/dashboard`), Employee directory & soft-exit, Timesheet approvals, roll-up & CSV export, Projects, Leave approval queue, Holidays, Leave types & balances, Onboarding & template management, Offboarding & exit templates, Audit trail | `/ui/hr/dashboard` |
| `EMPLOYEE` | Self-service portal (`/ui/me/dashboard`), Weekly timesheet, Profile (phone update only), Leave balances & requests, Onboarding tasks, Resignation & exit tasks | `/ui/me/dashboard` |

### Employee Lifecycle State Machine

```text
Employee created by HR ──► ONBOARDING ──(all onboarding_task VERIFIED)──► ACTIVE
                                                                             │  ▲
                                         (separation ACCEPTED)               │  │ (resignation WITHDRAWN)
                                                                             ▼  │
                                                                         NOTICE_PERIOD
                                                                             │
                                         (all exit_task DONE/VERIFIED        │
                                          & HR completes separation)         ▼
                                                                           EXITED (final, read-only,
                                                                                   users.enabled = false,
                                                                                   sessions expired,
                                                                                   PENDING leaves CANCELLED)
```

### Onboarding, Leave & Offboarding Rules

1. **Onboarding:** Creating an employee sets status `ONBOARDING`, provisions a linked `users` account with a 12-character temporary password (`must_change_password = true`, displayed once to HR), and clones `onboarding_task_template` rows. Once HR verifies the last `DONE` task, the employee promotes automatically to `ACTIVE`.
2. **Leave Management:** Leave days count Mon–Fri excluding dates in `holiday`. Overlap (`PENDING`/`APPROVED` → `409`), insufficient balance (`422`), past start dates, cross-year spans, and HR self-approval (`403`) are blocked. Approval deducts balance and updates `leave_request` in one `@Transactional` boundary; rejection requires a comment.
3. **Offboarding:** Only `ACTIVE` employees with zero open requests can submit a separation (`SUBMITTED`, `requested_last_day >= today`). HR accepts (`ACCEPTED`, employee → `NOTICE_PERIOD`, exit tasks generated from `exit_task_template`) or rejects with a comment. Employees may withdraw before `COMPLETED` (reverting `NOTICE_PERIOD → ACTIVE`). Completing separation (`IN_CLEARANCE → COMPLETED`) requires zero `PENDING` exit tasks and atomically sets `EXITED`, disables `users.enabled`, expires sessions via `SessionRegistry`, and cancels all `PENDING` leave requests.

---

## Database Schema & ER Diagram (Flyway V1–V7)

| Migration | Tables Added / Seeded |
| :--- | :--- |
| `V1__create_employee_table.sql` | `employee` (with self-referencing `manager_id` FK) |
| `V2__create_users_table.sql` | `users` (nullable 1:1 `employee_id` FK for pure HR admins) |
| `V3__create_leave_tables.sql` | `holiday`, `leave_type` (seeds 3 default types), `leave_balance`, `leave_request` |
| `V4__create_onboarding_tables.sql` | `onboarding_task_template` (seeds 4 default tasks), `onboarding_task` |
| `V5__create_offboarding_tables.sql` | `separation_request`, `exit_task_template` (seeds 4 default tasks), `exit_task` |
| `V6__create_audit_log_table.sql` | `audit_log` (`ON DELETE SET NULL` FK to `users`) |
| `V7__create_timesheet_tables.sql` | `project` (seeds `INT-BENCH`, `INT-LEARN`), `timesheet` (unique per employee + `week_start`), `timesheet_entry` (`ON DELETE CASCADE`) |

```mermaid
erDiagram
    employee ||--o{ employee : "manager_id"
    employee ||--o| users : "employee_id"
    employee ||--o{ leave_balance : "employee_id"
    leave_type ||--o{ leave_balance : "leave_type_id"
    employee ||--o{ leave_request : "employee_id"
    leave_type ||--o{ leave_request : "leave_type_id"
    users ||--o{ leave_request : "reviewed_by"
    employee ||--o{ onboarding_task : "employee_id"
    users ||--o{ onboarding_task : "verified_by"
    employee ||--o{ separation_request : "employee_id"
    separation_request ||--o{ exit_task : "separation_request_id"
    employee ||--o{ exit_task : "employee_id"
    users ||--o{ exit_task : "verified_by"
    users ||--o{ audit_log : "actor_user_id"
    employee ||--o{ timesheet : "employee_id"
    users ||--o{ timesheet : "reviewed_by"
    timesheet ||--o{ timesheet_entry : "timesheet_id"
    project ||--o{ timesheet_entry : "project_id"

    employee {
        bigint employee_id PK
        int employee_code UK
        varchar first_name
        varchar last_name
        varchar email UK
        varchar phone_no
        varchar department
        varchar designation
        decimal salary
        date joining_date
        varchar status
        bigint manager_id FK
        date exit_date
    }

    users {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar role
        boolean enabled
        boolean must_change_password
        bigint employee_id FK
    }

    holiday {
        bigint id PK
        date holiday_date UK
        varchar name
    }

    leave_type {
        bigint id PK
        varchar name UK
        int yearly_quota
        boolean carry_forward
    }

    leave_balance {
        bigint id PK
        bigint employee_id FK
        bigint leave_type_id FK
        int leave_year
        int allocated
        int used
    }

    leave_request {
        bigint id PK
        bigint employee_id FK
        bigint leave_type_id FK
        date start_date
        date end_date
        int days
        varchar status
        bigint reviewed_by FK
    }

    onboarding_task_template {
        bigint id PK
        varchar title
        varchar owner
        int due_after_days
    }

    onboarding_task {
        bigint id PK
        bigint employee_id FK
        varchar title
        varchar owner
        varchar status
        date due_date
        bigint verified_by FK
    }

    separation_request {
        bigint id PK
        bigint employee_id FK
        date requested_last_day
        date approved_last_day
        varchar status
    }

    exit_task_template {
        bigint id PK
        varchar title
        varchar owner
        int due_after_days
    }

    exit_task {
        bigint id PK
        bigint employee_id FK
        bigint separation_request_id FK
        varchar title
        varchar owner
        varchar status
        date due_date
        bigint verified_by FK
    }

    audit_log {
        bigint id PK
        bigint actor_user_id FK
        varchar actor_email
        varchar action
        varchar entity_type
        bigint entity_id
        varchar details
        timestamp created_at
    }

    project {
        bigint id PK
        varchar code UK
        varchar name
        varchar client_name
        varchar default_billing_type
        boolean active
    }

    timesheet {
        bigint id PK
        bigint employee_id FK
        date week_start
        varchar status
        timestamp submitted_at
        bigint reviewed_by FK
        varchar reviewer_comment
    }

    timesheet_entry {
        bigint id PK
        bigint timesheet_id FK
        bigint project_id FK
        date work_date
        decimal hours
        varchar work_location
        varchar billing_type
        varchar description
    }
```

---

## Package Structure

```text
managment/src/main/java/employee/managment/
├── ManagmentApplication.java
├── audit/          # V6 audit log entity, AuditService, AuthAuditListener, HR Audit UI/REST
├── auth/           # SecurityConfig, UserAccount, CustomUserDetailsService, SessionManagementService, PasswordService
├── common/         # Shared enums (TaskOwner, TaskStatus), ApiErrorResponse, HomeController, Global & UI exception handlers
├── dashboard/      # DashboardService, HrDashboard* & MeDashboard* controllers, KPI summary DTOs
├── employee/       # Employee, EmployeeStatus, EmployeeService, EmployeeProfileService, HR & Me controllers
├── leave/          # Holiday, LeaveType, LeaveBalance, LeaveRequest, WorkingDaysCalculator, LeaveRequestService, UI/REST
├── notification/   # NotificationService & EmailNotificationService (Spring Mail, guarded by app.mail.enabled)
├── onboarding/     # OnboardingTaskTemplate, OnboardingTask, OnboardingService, HR & Me UI/REST
├── separation/     # SeparationRequest, ExitTaskTemplate, ExitTask, SeparationService, HR & Me UI/REST
└── timesheet/      # Project, Timesheet, TimesheetEntry, TimesheetService, ProjectService, HR & Me UI/REST, CSV export
```

---

## Prerequisites & Local Setup

1. **Java 21 (JDK 21)**
2. **MySQL 8.x** running on `localhost:3306` (`employee_db` is auto-created by JDBC URL `createDatabaseIfNotExist=true`, or create it manually: `CREATE DATABASE IF NOT EXISTS employee_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;`)
3. Bundled Maven Wrapper (`./mvnw` or `.\mvnw.cmd`)

---

## Environment Variables & First HR Account

On startup, `AdminUserSeeder` creates the first HR administrator from `DEFAULT_HR_EMAIL` and `DEFAULT_HR_PASSWORD` when `app.seed.hr.enabled=true` and that account does not exist yet.

> **There are no built-in credentials.** Before the first start, set both variables yourself (password at least 8 characters). If no HR account exists and they are not set, the app refuses to start and says so. Once an HR account exists you can unset them.
>
> ```powershell
> $env:DEFAULT_HR_EMAIL = "you@example.com"; $env:DEFAULT_HR_PASSWORD = "<choose-a-strong-password>"
> ```

| Variable | Default (`application.yaml`) | Purpose |
| :--- | :--- | :--- |
| `SERVER_PORT` | `8080` | HTTP port |
| `DB_URL` | `jdbc:mysql://localhost:3306/employee_db?...` | MySQL connection string |
| `DB_USERNAME` | `root` | MySQL username |
| `DB_PASSWORD` | `password` | MySQL password |
| `SEED_HR_ENABLED` | `true` | Seed initial HR account when none exists |
| `DEFAULT_HR_EMAIL` | *(none, required on first start)* | Initial HR admin email |
| `DEFAULT_HR_PASSWORD` | *(none, required on first start)* | Initial HR admin password (8+ characters) |
| `APP_MAIL_ENABLED` | `false` | Enable SMTP email delivery (`true` / `false`) |
| `APP_BRAND_NAME` | `Orbit` | Product name shown in titles, sidebar and login |
| `APP_BRAND_TAGLINE` | `Employee Lifecycle Portal` | Tagline under the brand name |
| `APP_MAIL_FROM` | `no-reply@orbit.local` | Sender address |
| `MAIL_HOST` | `localhost` | SMTP host |
| `MAIL_PORT` | `1025` | SMTP port |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | *(empty)* | SMTP credentials |
| `MAIL_SMTP_AUTH` / `MAIL_SMTP_STARTTLS` | `false` | SMTP auth & STARTTLS flags |

---

## How to Run

From the `managment/` directory:

```powershell
# Windows
.\mvnw.cmd spring-boot:run
```

```bash
# Linux / macOS
./mvnw spring-boot:run
```

Open **`http://localhost:8080/login`** and sign in with the HR account you set through `DEFAULT_HR_EMAIL` / `DEFAULT_HR_PASSWORD`.

---

## UI Routes & REST API Endpoints

### Shared & Auth Routes

| Access | Route | Description |
| :--- | :--- | :--- |
| Public | `GET /`, `GET /login` | Redirects / renders login page |
| Authenticated | `GET /dashboard` | Role redirect (`/ui/hr/dashboard` or `/ui/me/dashboard`) |
| Authenticated | `GET`, `POST /change-password` | Password update page |
| Authenticated | `POST /logout`, `GET /api/csrf` | Session logout & CSRF token lookup |

### HR Routes (`/ui/hr/**` & `/api/hr/**` — `ROLE_HR`)

| Domain | Web UI (`/ui/hr/**`) | REST API (`/api/hr/**`) |
| :--- | :--- | :--- |
| **Dashboard & Audit** | `/dashboard`, `/audit-logs` | `GET /dashboard`, `GET /audit-logs` |
| **Employees** | `/employees`, `/employees/new`, `/employees/{id}`, `/employees/{id}/edit`, `POST .../status`, `POST .../deactivate` | `GET/POST /employees`, `GET/PUT/DELETE /employees/{id}`, `GET /employees/search` |
| **Leaves & Calendar** | `/holidays`, `/leave-types`, `/leave-balances/allocate`, `/leave-balances/bulk-grant`, `/leaves`, `POST /leaves/{id}/approve\|reject` | `CRUD /holidays`, `CRUD /leave-types`, `GET/PUT /leave-balances`, `POST /leave-balances/bulk-grant`, `GET /leave-requests`, `POST /leave-requests/{id}/approve\|reject` |
| **Onboarding** | `/onboarding`, `/onboarding/employees/{employeeId}`, `POST /onboarding/tasks/{taskId}/complete\|verify`, `/onboarding/templates` | `CRUD /onboarding/templates`, `GET /onboarding/overview`, `GET /onboarding/employees/{employeeId}/tasks`, `POST /onboarding/tasks/{taskId}/complete\|verify` |
| **Timesheets & Projects** | `/timesheets?week=`, `/timesheets/{id}`, `POST /timesheets/{id}/approve\|reject`, `/timesheets/export?week=` (CSV), `/projects`, `POST /projects/{id}/active` | `GET /timesheets?week=`, `GET /timesheets/{id}`, `POST /timesheets/{id}/approve\|reject`, `GET/POST /projects`, `PATCH /projects/{id}/active?value=` |
| **Offboarding** | `/separations`, `/separations/{id}`, `POST /separations/{id}/accept\|reject\|start-clearance\|complete`, `/separations/templates` | `CRUD /exit-templates`, `GET /separations`, `GET /separations/{id}`, `POST /separations/{id}/accept\|reject\|start-clearance\|complete`, `POST /exit-tasks/{taskId}/complete\|verify` |

### Employee Self-Service Routes (`/ui/me/**` & `/api/me/**` — `ROLE_EMPLOYEE`)

| Domain | Web UI (`/ui/me/**`) | REST API (`/api/me/**`) |
| :--- | :--- | :--- |
| **Portal & Account** | `/dashboard`, `/profile`, `POST /profile/phone` | `GET /account`, `GET /dashboard`, `GET /profile` |
| **Timesheet** | `/timesheet?week=`, `POST /timesheet/entries`, `POST /timesheet/entries/{id}/delete`, `POST /timesheet/submit` | `GET /projects`, `GET /timesheet?week=`, `POST /timesheet/entries`, `DELETE /timesheet/entries/{id}`, `POST /timesheet/submit?week=` |
| **Leaves** | `/leaves`, `POST /leaves/{id}/cancel` | `GET /holidays`, `GET /leave-types`, `GET /leave-balances`, `GET/POST /leaves`, `POST /leaves/{id}/cancel` |
| **Onboarding** | `/onboarding`, `POST /onboarding/tasks/{taskId}/complete` | `GET /onboarding/tasks`, `POST /onboarding/tasks/{taskId}/complete` |
| **Separation** | `/separation`, `POST /separation/{id}/withdraw`, `POST /separation/tasks/{taskId}/complete` | `GET/POST /separations`, `GET /separations/current`, `POST /separations/{id}/withdraw`, `POST /separations/tasks/{taskId}/complete` |

---

## Testing REST APIs with HTTP Basic & CSRF

CSRF stays enabled for session-authenticated endpoints (including `/api/**` when called alongside HTTP Basic/cookies). For mutating API calls (`POST`, `PUT`, `DELETE`):

```bash
# 1. Fetch CSRF token & save session cookie (use your own HR email and password)
curl -c cookies.txt -u "$HR_EMAIL:$HR_PASSWORD" http://localhost:8080/api/csrf
# Response: {"headerName":"X-CSRF-TOKEN","parameterName":"_csrf","token":"<TOKEN>"}

# 2. Send mutating request with cookie + X-CSRF-TOKEN header
curl -b cookies.txt -u "$HR_EMAIL:$HR_PASSWORD" \
  -H "Content-Type: application/json" \
  -H "X-CSRF-TOKEN: <TOKEN>" \
  http://localhost:8080/api/hr/dashboard
```

---

## Automated Tests

Tests run against an in-memory **H2** database configured in **MySQL compatibility mode** (`application-test.yaml`) with **Flyway V1–V7** and `ddl-auto: validate` enabled:

```powershell
cd managment
.\mvnw.cmd test
```
