# Compose UI Migration Note (Phase 0)

The root React/Vite showcase (`src/`) is retained **only** so the AI Studio browser preview continues to build and run in a Node-only environment. The target client for Elevate is **Compose Multiplatform only** (`:app:shared`, `:app:androidApp`, `:app:desktopApp`, `:app:webApp`).

## Screens Worth Copying Into Compose

1. **Auth screen (`src/components/AuthScreen.tsx`)** — Split campus panel + compact form card, clear inline validation on blur, sign-in / sign-up / invite-token field toggle driven by server signup mode.
2. **Overview (`src/components/OverviewView.tsx`)** — Greeting, concise jurisdiction/designation subtitle, 3 key counters (Accounts, Certificates/CPTD points, Badges), direct quick actions.
3. **Directory (`src/components/DirectoryView.tsx`)** — Persistent search/filter bar above scannable rows with status text labels and quick Profile/Portfolio navigation.
4. **Profile (`src/components/ProfileView.tsx`)** — Read-only lock banner with Restore action for `Archived` accounts, SACE/PERSAL verification states, optional school EMIS picker, privacy-redacted sensitive fields.
5. **Portfolio & Learning (`src/components/PortfolioView.tsx`)** — Indicative 150-point 3-year SACE CPTD cycle meter, prerequisite lock cues on certificates, enrolments/evidence review loop.
6. **Activity / Audit Log (`src/components/ActivityView.tsx`)** — Filterable actor + action + target + reason timeline with copyable request IDs.

## Removing the React Demo Locally

Once exported to a JDK 17+ / Gradle 9.1+ workspace (outside this Node-only container), remove the React demo with:

```bash
rm -rf src public index.html package.json bun.lock tsconfig.json vite.config.ts metadata.json
```

And regenerate missing Gradle wrapper binaries with:

```bash
gradle wrapper --gradle-version 9.1.0
```
