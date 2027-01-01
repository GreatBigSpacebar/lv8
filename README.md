# Elevate

Kotlin Multiplatform + Ktor platform for the Eastern Cape Department of Education (ECDOE) professional development, personnel governance, CPTD tracking, compliance reporting, and credential verification — paired with a browser-only React/Vite **showcase** at the repository root.

## Architecture

- **`:core`** (`core/`) — Shared KMP domain layer:
  - Personnel aggregate, profile privacy redaction, `AccountLifecycle` transitions, `VerificationStatus` (`Unverified` / `Pending` / `Verified` / `Rejected`), optional `schoolEmis`, SGB educators allowed without PERSAL, case-insensitive RFC 5322 `EmailAddress`.
  - Structured ECDOE geography (`EcdoeGeography`: 12 districts, linked CMCs, optional EMIS school catalog).
  - Pure RBAC engine (`Grant`, `RoleKey`, `PermissionScope`: `Self` / `Circuit` / `District` / `Province`, `DefaultRoles`, `can(...)`, `SignupMode`, `AuditLogEntry`).
  - Learning & evidence models (`AwardRecord` with verification code & revocation, `Programme`, `WorkshopSession`, `Enrollment`, `EvidenceSubmission`, indicative 150-pt 3-year `CptdCycleSummary`, `UploadPolicy`).
  - Reporting models (`DistrictComplianceReport`, `<5` small-group suppression via `ReportingPrivacy`).
- **`:server`** (`server/`) — Ktor + Koin + Exposed + HikariCP (`connectionInitSql` schema `search_path`) + **Flyway** (`V1`–`V3` SQL migrations) + Argon2id + JWT (`tv` token-version revocation checked on every request) + sliding-window rate limits + dev-only `.dev-outbox` email sender + malware-policy upload check + pure-Kotlin compact PDF & CSV export.
- **`:app:shared`** (`app/shared/`) — Compose Multiplatform Material 3 client featuring shared Phase 3 UX primitives (`AsyncState`, 500ms/200ms `DelayedSpinner`, `SkeletonRow`, `TailoredEmptyState`, `ScopedErrorBanner` w/ copyable request ID, `LockedSubmitButton`, `ValidatedTextField`, `VerificationBadge`), multiplatform Ktor HTTP client (`ElevateApiClient`), and **Room 3** offline cache (`ElevateLocalDatabase` for profiles, awards, materials, and idempotent offline queue).
- **`:app:androidApp`**, **`:app:desktopApp`**, **`:app:webApp`** — Platform entry points sharing `:app:shared`.
- **React Showcase** (`src/`, `index.html`, `vite.config.ts`) — Preview-only showcase kept so browser previews work inside Node.js environments. See [`docs/COMPOSE_UI_MIGRATION.md`](docs/COMPOSE_UI_MIGRATION.md) for how to copy any desired visual polish into Compose and remove the showcase locally.

## Key Security & Operational Defaults

- **No silent in-memory fallback**: `:server` requires PostgreSQL (`PGSQL_URL` and `PGSQL_PW`) **or** explicit `ELEVATE_DEMO_MODE=true`. Starting without either fails fast.
- **First provincial admin (`--bootstrap-admin`)**: No privileged password is hardcoded. Set `ELEVATE_BOOTSTRAP_ADMIN_EMAIL`, `ELEVATE_BOOTSTRAP_ADMIN_USERNAME`, and `ELEVATE_BOOTSTRAP_ADMIN_PASSWORD` (12+ chars) and run `:server` with `--bootstrap-admin`.
- **Token-only signup by default**: New installations default to `TOKEN_ONLY`. Invite tokens are single-use, 72-hour expiring, SHA-256-hashed at rest, and bound to the invited email address.
- **Deferred email contract**: Set `ELEVATE_EMAIL_MODE=dev` in local development to write messages to `.dev-outbox/` (gitignored). Without it, email sends explicitly report `failed`. Raw tokens are never written to application logs.
- **Open `/authn/forgot-password` is disabled** (`410 Gone`). Use `/authn/password-reset/request` and `/authn/password-reset/confirm` with single-use expiring tokens.
- **JWT secret**: Required (`32+` characters in `JWT_SECRET`) whenever `ELEVATE_DEMO_MODE != true`.
- **Post-purge retention**: Hard-deleted accounts are queued in `purge_retention_queue` for anonymisation after a maximum of 120 days.

## Key Ktor Server Endpoints

| Area | Endpoints |
| :--- | :--- |
| Health & Catalogs | `GET /health`, `GET /api/v1/catalog/{certificates,badges}`, `GET /api/v1/geography/{circuits,schools}`, `GET /api/v1/verify/{code}` (public QR status) |
| Auth & Account Security | `GET /authn/signup-mode`, `POST /authn/{signin,signup,signout,signout-all,change-password,email-verify/confirm}`, `POST /authn/password-reset/{request,confirm}` (`POST /authn/forgot-password` → `410`) |
| Personnel & Portfolio | `GET /api/v1/user/{my-user,directory,{id},{id}/portfolio}`, `PUT /api/v1/user/{id}/{profile,credentials,password,status}`, `POST /api/v1/user/{archive,purge-archived}`, `POST/DELETE /api/v1/user/{id}/portfolio/{certificates,badges}` |
| Admin (RBAC-checked) | `GET/PUT /api/v1/admin/settings/signup-mode`, `GET/POST /api/v1/admin/invites`, `POST /api/v1/admin/invites/{id}/{resend,revoke}`, `POST/DELETE /api/v1/admin/users/{id}/roles`, `POST /api/v1/admin/users/{id}/grants`, `PUT /api/v1/admin/users/{id}/verification`, `GET /api/v1/admin/audit` |
| Learning & Evidence | `GET/POST /api/v1/programmes`, `GET/POST /api/v1/sessions`, `POST /api/v1/sessions/{id}/{enroll,checkin}`, `GET/POST /api/v1/evidence`, `POST /api/v1/evidence/{id}/review`, `GET /api/v1/users/{id}/{awards,cptd}`, `POST /api/v1/awards/{id}/revoke` |
| Reporting & Offline Sync | `GET /api/v1/reports/{compliance,export.csv,export.pdf}`, `POST /api/v1/sync/offline` |

## Running Locally

### KMP & Ktor (requires JDK 17+, Gradle 9.1+, PostgreSQL 16+ for DB mode)
1. Copy `.env.example` to `.env` and configure variables (or set `ELEVATE_DEMO_MODE=true ELEVATE_EMAIL_MODE=dev` for local demo).
2. Bootstrap the first provincial admin (when using PostgreSQL): `gradle :server:run --args="--bootstrap-admin"`.
3. Run server: `gradle :server:run` (runs Flyway migrations `V1`–`V3` automatically on PostgreSQL startup).
4. Run tests: `gradle :core:jvmTest :server:test`.
5. Run apps: `gradle :app:desktopApp:run`, `gradle :app:androidApp:assembleDebug`, or `gradle :app:webApp:wasmJsBrowserDevelopmentRun`.

See [`.github/workflows/ci.yml`](.github/workflows/ci.yml) for the automated test and compile matrix.

### React Showcase (Node.js 22 / npm)
```bash
npm install
npm run dev
```

## Verification Note

This repository was edited inside a Node.js-only container without a JDK, Gradle runtime, Android SDK, or PostgreSQL instance. The React showcase builds and lints cleanly here, while **all Kotlin/Gradle/Room/Flyway/SQL changes must be compiled and verified locally** (or via GitHub Actions CI) with JDK 17+, Gradle 9.1+, and PostgreSQL 16.
