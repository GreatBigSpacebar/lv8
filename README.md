# Elevate

Kotlin Multiplatform + Ktor MVP for the Eastern Cape Department of Education (ECDOE) professional development, personnel profile, account lifecycle, and portfolio platform — paired with an interactive React/Vite browser **showcase** at the repository root.

## Project Structure

- **`:core`** (`core/`) — Shared Kotlin Multiplatform domain layer: `UserAggregate`, `UserProfile`, `UserCredentials`, `UserStatus`, `Designation`, `EducationJurisdiction` (Head Office, 12 ECDOE districts, custom CMCs), RFC 5322 `EmailAddress`, `ContactNumber`, `UserId` (UUID v7), `Portfolio` / `ElevateCatalog` with certificate prerequisites, `DomainEvent`, `EventPublisher`, `UserDomainError`, `Codec`, and API DTOs.
- **`:server`** (`server/`) — Ktor + Koin + Exposed + HikariCP + PostgreSQL + Argon2id + JWT MVP backend.
- **`:app:shared`** (`app/shared/`) — Compose Multiplatform Material 3 MVP (Auth, Overview, Directory, Profile with archived lock, Portfolio with prerequisite validation, Activity log) driven by `ElevateStateHolder`.
- **`:app:androidApp`**, **`:app:desktopApp`**, **`:app:webApp`** — Platform entry points sharing `:app:shared`.
- **React Showcase** (`src/`, `index.html`, `vite.config.ts`) — Browser-only showcase preview backed by `localStorage` so the MVP workflows can be explored directly inside Node.js/web preview environments.

## Ktor Server MVP Endpoints

| Method | Path | Auth | Purpose |
| :--- | :--- | :--- | :--- |
| `GET` | `/health` | Public | Health check |
| `POST` | `/authn/signin` | Public | Verify Argon2id password, enforce `UserStatus`, issue JWT |
| `POST` | `/authn/signup` | Public | Validate uniqueness, hash password, persist account/profile/portfolio |
| `POST` | `/authn/signout` | Public | Sign-out confirmation |
| `POST` | `/authn/forgot-password` | Public | Reset password by username or email |
| `GET` | `/api/v1/user/my-user` | JWT | Current user aggregate, portfolio, and metadata |
| `GET` | `/api/v1/user/directory` | JWT | Paginated search/filter by status, designation, jurisdiction |
| `GET` | `/api/v1/user/{id}` | JWT | Retrieve user detail and portfolio |
| `PUT` | `/api/v1/user/{id}/profile` | JWT | Update profile (blocked when `Archived`; emits `UserContactAdded`) |
| `PUT` | `/api/v1/user/{id}/credentials` | JWT | Update unique username/email and `update_password` flag |
| `PUT` | `/api/v1/user/{id}/password` | JWT | Update Argon2id password hash and clear reset flag |
| `PUT` | `/api/v1/user/{id}/status` | JWT | Transition `UserStatus` |
| `POST` | `/api/v1/user/archive` | JWT | Bulk archive accounts |
| `POST` | `/api/v1/user/purge-archived` | JWT | Hard-delete archived accounts updated before cutoff epoch |
| `GET` | `/api/v1/user/{id}/portfolio` | JWT | Fetch user portfolio |
| `POST` / `DELETE` | `/api/v1/user/{id}/portfolio/certificates[/{code}]` | JWT | Award (with prerequisite validation) or revoke certificate |
| `POST` / `DELETE` | `/api/v1/user/{id}/portfolio/badges[/{name}]` | JWT | Award or revoke badge |
| `GET` | `/api/v1/catalog/certificates`, `/api/v1/catalog/badges` | Public | Certificate & badge catalogs |
| `GET` | `/api/v1/activity` | JWT | Recent persisted domain events |

### Server Environment Variables (Optional for Local Development)

You do **not** need any environment variables to run `:server` locally. When `PGSQL_URL` and `PGSQL_PW` are unset, the server automatically boots in **in-memory MVP mode** with seeded ECDOE demo accounts (`sdlamini`, `nmokoena`, `tndlovu`, `pnaidoo`, `padams`; default demo password `Elevate2027!`, overridable via `ELEVATE_DEMO_PASSWORD`). When `JWT_SECRET` is unset, a random ephemeral secret is generated per startup using `SecureRandom`.

For persistent/production deployments, copy `.env.example` to `.env` and set `PGSQL_URL`, `PGSQL_PW` (plus optional `PGSQL_USR`, `SCHEMA_OWNR`, `SCHEMA_NAME`), and `JWT_SECRET` to switch automatically to PostgreSQL + Exposed. Check `GET /health` to verify whether `"storage"` is `"in-memory"` or `"postgresql"`.

## Running Locally

### KMP & Ktor (requires JDK 17+, Gradle, Android SDK for Android, PostgreSQL for `:server`)
- Server: `gradle :server:run`
- Desktop: `gradle :app:desktopApp:run`
- Android: `gradle :app:androidApp:assembleDebug`
- Web (Compose Wasm/JS): `gradle :app:webApp:wasmJsBrowserDevelopmentRun`
- Server tests: `gradle :server:test`

### React Showcase (Node.js 22 / npm)
```bash
npm install
npm run dev
```
Demo showcase accounts use password `Elevate2027!`.

## Notes on Restored Files

- Binary files that cannot be recreated as plain text (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `app/androidApp/src/main/res/mipmap-*/*.png`, and `compose-multiplatform.xml`) should be restored from `GreatBigSpacebar/lv8` on GitHub or regenerated with `gradle wrapper`.
- `gradle/libs.versions.toml` and `gradle/exposed.versions.toml` were reconstructed to match the plugin and dependency aliases referenced in the original Gradle scripts; verify exact library versions against your local Maven/Gradle cache when building.
