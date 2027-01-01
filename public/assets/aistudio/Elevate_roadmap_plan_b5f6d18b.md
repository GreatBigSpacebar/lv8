# Elevate roadmap plan

Jan 1, 2027 · @Gram

Elevate will serve both educator development and district HR reporting, as one loop: a workshop leads to evidence, review, an award and then a report. It gets a safe, buildable baseline first, then authorization, accounts and admin, a UI/UX pass, and then the learning, reporting and offline features. The client is Compose only. Anyone can sign up, with a token-only mode that an administrator can switch on.

## Phase 0: Safe, buildable baseline

Start by closing the open password reset: anyone who knows a username or email can take over that account.

- [ ] Disable `/authn/forgot-password`
- [ ] Restore the Gradle wrapper, app icons and tests from commit `f580eb2`
- [ ] Fix versions so Kotlin supports `Uuid.generateV7()` and the Android Gradle Plugin supports the `android {}` block
- [ ] Accept capital letters in email addresses
- [ ] Apply the database schema on every pooled connection
- [ ] Make signup a single transaction and validate name lengths
- [ ] Replace automatic table creation with versioned migrations, and add CI
- [ ] Require an explicit flag for demo mode, load or document environment variables correctly, and ignore `.env`
- [ ] Remove the React demo, after noting screens worth copying into Compose

**Done when:** a clean checkout builds, tests pass and the server runs on PostgreSQL.

These findings come from reading the code. The Kotlin build was not run.

## Phase 1: Authorization

Build permission checks before new management features, so every new route is protected from the start. Today any signed-in user can change or delete any account.

Roles bundle generic grants. Specific grants give granular permissions. The check looks for a direct grant first, then a role that holds it, and otherwise denies.

```kotlin
fun can(actor: UserId, grant: Grant, target: Target): Boolean =
    directGrants(actor).any { it.grant == grant && it.scope.covers(target) } ||
    roleAssignments(actor).any { grant in it.role.grants && it.scope.covers(target) }
```

- [ ] Add tables `grants`, `roles`, `role_grants`, `user_roles` and `user_grants`
- [ ] Name grants `resource.action`, such as `user.read` or `certificate.award`
- [ ] Scope each assignment to self, a circuit, a district or the whole province
- [ ] Check permissions on each request, not from the token, so revocation is immediate
- [ ] Stop anyone granting what they don’t hold, or removing the last administrator
- [ ] Create the first administrator from a server command
- [ ] Keep designation as HR information only
- [ ] Seed four roles: educator, facilitator or moderator, circuit or district official, and head office administrator
- [ ] Add a circuit (CMC) list with each circuit’s district; today a circuit is free text
- [ ] Record who did what, when and why in an audit log

**Done when:** every protected route has allow and deny tests.

## Phase 2: Accounts, profiles and admin

An administrator should be able to do all routine work in the app.

- [ ] Accounts: email verification, expiring reset links, password change that asks for the current one, session revocation and rate limits
- [ ] Lifecycle: defined transitions between Active, Locked, Suspended, Archived and Deleted
- [ ] Profiles: server-side validation, and limits on who sees race, disability, date of birth and PERSAL number
- [ ] Client: connect the Compose app to the server
- [ ] Admin page: user search and editing, status and bulk actions, roles and grants, certificates and badges, invitations and an audit log
- [ ] Mark SACE and PERSAL numbers as unverified, pending or verified, and let SGB educators without a PERSAL number proceed
- [ ] Record each person’s school where possible, as an optional field picked from a list keyed by EMIS number
- [ ] Delete or anonymise a purged account’s award and audit records within 120 days, including the backup copies

### Signup modes and invite tokens

An administrator switches signup between **open** and **token only**. A new installation should default to token only.

1. An admin with the `invite.create` grant enters the person’s email.
2. The server generates a long random token and stores only its hash.
3. Elevate emails the token to that address, and the admin never needs to handle it.
4. The person signs up with the same email and the token.
5. The server checks both, creates the account and marks the token used, in one transaction.

The Invitations tab shows whether each email was sent or failed. Resending issues a new token and cancels the old one. The token is never written to logs or the audit trail.

**Real email delivery is deferred.** For development, a prepared patch (not yet applied) adds an outbox: setting `ELEVATE_EMAIL_MODE=dev` writes each message to a local `.dev-outbox` folder instead of sending it. Those files contain live tokens, so this mode is never for production. Without the setting, every send reports as failed.

| Rule | Behaviour |
| --- | --- |
| Use | Once only |
| Expiry | 72 hours by default |
| Email match | Bound to the invited address, ignoring capital letters |
| Revocation | Admins can revoke; reissuing cancels the old token |
| Errors | One message for wrong, expired or mismatched tokens |
| Abuse | Attempts are rate limited |
| Enforcement | On the server; the app only shows or hides the field |
| Audit | Creation, sending, revocation, use and signup mode changes |

Also add the `invite.revoke` and `settings.signup_mode` grants.

**Done when:** an administrator can do routine work without touching the database, and token-only mode rejects signups without a valid token.

## Phase 3: UI/UX pass

Build these as shared Compose components during Phase 2, then check every data-driven screen against them.

- [ ] Preserve navigation, headers and search while data loads
- [ ] Delay the spinner about 500 ms; once visible, hold it at least 200 ms
- [ ] Match skeleton bounds to rows; fade stale rows on refresh
- [ ] Use optimistic updates only for low-risk toggles, with rollback (never roles, status, passwords or awards)
- [ ] Keep unloaded data distinct from an empty list and a failed fetch
- [ ] Tailor empty copy: 3–4 word title, about 13-word body, one action
- [ ] Isolate errors to the widget or account, with retry and a copyable ID
- [ ] Lock submit button width, show an inline spinner and block double taps
- [ ] Validate on blur, clear on fix, keep the draft, pair icon with text
- [ ] Provide fallback icons and explicit missing-value labels (such as “Not provided”); compact numbers above 1,000

**Done when:** each screen passes with slow, empty and failing responses.

## Phase 4: Learning and evidence

Replace manual awards with a loop: enrol, attend or submit evidence, review, then award.

- [ ] Store each award as a record (date, awarder, status, points) instead of a list of codes
- [ ] Add programmes, sessions, enrolments and evidence submissions
- [ ] Award automatically only when every requirement is met and evidence is approved; nobody reviews their own
- [ ] Protect uploads: size and file-type limits, malware scanning, restricted access, and no unnecessary learner details
- [ ] Show progress through the three-year CPTD cycle

SACE requires [at least 150 PD points per three-year cycle](https://www.sace.org.za/assets/documents/uploads/sace_41912-2025-11-21-CPTD_Handbook_January_2014.pdf) across teacher-initiated, school-initiated and externally initiated activities. Department trainings (capacity building or professional development) carry points. [SACE’s schedule](https://www.sace.gov.za/Documentation/PROFESSIONAL%20DEVELOPMENT%20POINTS%20SCHEDULE.pdf) gives employer-run workshops and conferences 15 to 45 points by length, and activities of six days or more need SACE endorsement. Confirm current values before building them in. SACE keeps the official record, so Elevate shows its totals as indicative. The handbook dates from 2014, so confirm the current rules with SACE.

**Done when:** an educator can go from enrolment to an approved award, and every step is audited.

## Phase 5: District reporting

Reports answer practical questions, such as which circuits are behind on moderation training.

- [ ] Show CPTD progress, certificate coverage and pending approvals, limited to the viewer’s scope
- [ ] Show equity breakdowns as totals only, hiding very small groups so people can’t be identified
- [ ] Export CSV and PDF reports, and audit each export; keep the format easy to change, and approach SACE about a shared one

**Done when:** a district official can produce the quarterly report without seeing other districts.

## Phase 6: Offline use and verification

- [ ] Cache profiles, portfolios and materials on the device with Room; the dependencies are declared but no database exists yet
- [ ] Queue evidence and check-ins offline; the server validates them and ignores duplicates
- [ ] Keep downloads small, with compressed PDFs
- [ ] Add QR verification links that show minimal details and reflect revoked awards

**Done when:** an educator can work offline and sync without losing or duplicating records.

## Decisions

| Topic | Decision |
| --- | --- |
| Client | Compose only |
| Signup | Open or token only; new installations default to token only |
| District administrators | Manage their own district |
| Invite delivery | Elevate emails the token |
| Email service | Deferred; development uses the local outbox |

Email delivery must be in place before real users can receive invitations, password resets or verification messages.

## SACE and records

| Topic | Decision |
| --- | --- |
| SACE points | Department trainings carry them |
| Sharing data with SACE | No known way to accept outside data; approach SACE about collaborating |
| School on profiles | Recorded where possible |
| Records after an account is purged | Kept 120 days at most |
