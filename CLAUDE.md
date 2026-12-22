# SplitKaro

Splitwise-style expense-splitting app. Called Splitter until December 2026; code, database and
containers keep the internal name `splitter`. Spring Boot backend + React frontend, MySQL.

## Commands

```bash
docker compose up -d                       # MySQL 8.4 on localhost:3306 (db/user/pass: splitter)

cd backend
./mvnw spring-boot:run                     # API on :8080, Swagger UI at /swagger-ui.html
./mvnw test                                # unit + ArchUnit tests (*Test)
./mvnw verify                              # + integration tests (*IT, Testcontainers MySQL; needs Docker)

cd frontend
npm run dev                                # :5173, proxies /api /oauth2 /login to :8080
npm test                                   # Vitest + Testing Library
npm run lint && npm run build              # oxlint, tsc -b, vite build
npm run generate:api                       # regenerate src/lib/api/schema.d.ts (backend must be running)

# The production stack, on a laptop (https://localhost, self-signed certificate)
DOMAIN=localhost docker compose -f docker-compose.prod.yml up --build --wait
DOMAIN=localhost docker compose -f docker-compose.prod.yml down    # -v drops its database too
```

Deploying: `docs/deploy-aws.md`.

## Module map

```
backend/src/main/java/com/splitter/
  domain/                pure Java: value objects, entities, rules (no Spring/JPA/Jackson)
  domain/split/          SplitStrategy + one class per SplitType, picked by SplitCalculator
  domain/settlement/     Balance, Payment, DebtSimplifier (greedy min-cash-flow), Settlement, Ledger, UserTotals
  domain/user/           User, ExternalIdentity, UserProfile, AuthProvider
  domain/group/          Group (immutable), GroupName, Membership
  domain/invite/         Invite, InviteToken (generates; stores only a SHA-256 hash)
  domain/expense/        Expense (immutable, versioned), ExpenseDetails (inputs + computed shares), Description
  domain/activity/       Activity, sealed ActivityDetails (one record per ActivityType), ExpenseSummary
  application/           use cases (services); transaction boundaries
  application/port/      interfaces for the outside world (LLM, notifications, FX...)
  infrastructure/        adapters: persistence, security, external APIs (implement ports)
  web/                   controllers, DTOs, GlobalExceptionHandler (ProblemDetail)
backend/src/main/resources/db/migration/   Flyway migrations (V{n}__desc.sql)

frontend/src/
  app/                   providers (TanStack Query), router
  pages/                 route-level components
  features/<name>/       hooks + components for one feature
  lib/api/               typed openapi-fetch client; schema.d.ts is generated, never hand-edit
  test/                  Vitest setup
```

## Design principles (non-negotiable)

Follow best design principles wherever possible and apply SOLID pragmatically:

- **Layering** is enforced by `ArchitectureTest` (ArchUnit). Web → application → domain;
  infrastructure implements application ports. Domain must not import Spring, JPA, Jackson or vendor SDKs.
- **SRP:** thin controllers; one reason to change per class (e.g. prompt building ≠ API call ≠ validation).
- **OCP:** add behaviour by adding classes — strategies collected by Spring into a registry
  (e.g. `SplitStrategy`), not growing `switch` statements.
- **LSP:** document interface contracts in Javadoc and enforce them with abstract contract tests
  every implementation extends (e.g. split shares always sum exactly to the total).
- **ISP:** small role interfaces (`ExpenseParser`, `ExpenseCategorizer`) — no fat `LlmService`.
- **DIP:** depend on ports; vendor code (OpenAI SDK for DeepSeek, Google OAuth) lives in infrastructure.
- Interfaces only where variation is real; no `FooService`/`FooServiceImpl` pairs for single implementations.
- Constructor injection with `final` fields; no `@Autowired` on fields in main code.
- Rich domain objects (e.g. `Money`), not getter/setter bags with all logic in services. YAGNI.

## Conventions

- Money: the `Money` value object, holding `long` paise. Never `double`, never raw `BigDecimal`.
  INR only for the MVP; rupees appear at the edges (`ofRupees` / `toRupees`), paise everywhere else.
- Schema is owned by Flyway; Hibernate runs with `ddl-auto: validate`. Never edit an applied migration.
- MySQL: InnoDB, utf8mb4, `BIGINT` amounts, `DATETIME(6)` timestamps.
- Errors: RFC 7807 `ProblemDetail`; never leak exception messages for unexpected errors.
- Database too busy (lock wait 5 s, connection 5 s, transaction 10 s) is 503 + `Retry-After`,
  never 409: the same request is worth sending again.
- CORS is off on purpose (`CorsIT`); browser and API share one origin, via Vite in development
  and nginx in production. New top-level backend paths must be added to both.
- Production-only settings go in `application-prod.yml`. Never publish the backend's port there:
  it trusts `X-Forwarded-*`, which only nginx may set.
- Security: `/api/**` returns 401 (no redirects); CSRF via `XSRF-TOKEN` cookie → `X-XSRF-TOKEN` header.
- Secrets only via environment variables / repo-root `.env` (git-ignored, imported by
  `spring.config.import`). See `.env.example`. GOOGLE_CLIENT_ID/SECRET must be set for the
  app and its tests to start; CI passes dummy values since Google is never called.
- Auth: Google OIDC, session cookie set by Spring (no tokens in JS). Users are keyed on the
  provider's `sub`, never email. Controllers get the caller from the `CurrentUser` port.
- Authorisation: membership is the unit of access. Read groups through
  `GroupRepository.findByIdForMember`, never the unscoped method, so the check cannot be
  skipped. A group the caller is not in answers **404, never 403** — a 403 would confirm the
  id exists and let anyone enumerate groups. 403 is only for a member who is not the creator.
- Invite links: the token is random, URL-safe, and only its SHA-256 hash is stored, so a
  link cannot be read back — issuing one always replaces the previous link. Say so in the UI.
- Time comes from the injected `Clock` bean, never `Instant.now()` in application code.
  Truncate to microseconds before storing, so what is returned equals what DATETIME(6) keeps.
- Expenses: shares are computed by the server once and stored next to the raw inputs; they
  are never recomputed. Deletes are soft (`deleted_at`) and `ExpenseRepository` has no read
  that returns deleted rows. Edits are `PUT` with the `version` read; a stale one is **409**.
- Money in JSON is a string (`"2400.50"`), never a number. Split errors (`InvalidSplitException`)
  show their message to the caller; other `IllegalArgumentException`s stay generic.
- Lists page by keyset cursor (`PageCursor` = `(created_at, id)`, opaque via `CursorCodec`), never by offset.
- Balances are computed on read, never stored: `LedgerQueries` sums in SQL, `Ledger` nets and
  checks the group sums to zero. Settlements are their own table, recorded or deleted, never edited.
- Group lock: anything that changes a group's members **or** its money calls
  `GroupRepository.lockForMember` as its **first** read (it prevents write skew between
  "add expense" and "leave"). Reads never lock. Leaving/removal needs a zero balance (409).
  Renames lock too (a feed entry's "from" must be what the last rename left); joining does not.
- Activity feed: every write appends one entry via the `ActivityLog` port **in the same transaction**
  (`append` is `Propagation.MANDATORY`); never after commit, and no events until a second consumer exists.
  Entries are snapshots (amounts, descriptions), insert-only; names are resolved at read time. A refused
  write logs nothing. New type = new `ActivityDetails` record + `ActivityType`; the exhaustive switches in
  `ActivityJsonMapper` and `ActivityAssembler` then fail to compile until handled. Stored JSON field names
  are written by hand there: never rename one without migrating existing rows.
- Tests: domain test-first with plain JUnit; API via Testcontainers ITs. Playwright is out of scope for now.
- Web response records need names unique across the whole API: OpenAPI keys types by simple name, so
  a clash silently drops one (and the frontend's generated types with it).
- Frontend money: strings from the API, whole paise for hints (`lib/money.ts`); the server computes
  shares. Editing an expense sends the version it was opened with, never a refreshed one.
- Frontend: server state in TanStack Query, forms with React Hook Form + Zod, styling with Tailwind.
- Vite proxies only what Spring owns: `/api`, `/oauth2`, `/login/oauth2`, `/v3/api-docs`,
  with changeOrigin false so Spring builds the Google redirect_uri against :5173. Never
  proxy a whole prefix the SPA routes on — `/login` is this app's own page.

## Roadmap

MVP phases: 0 foundation (done) · 1 domain core (done: Money, split strategies, DebtSimplifier) ·
2 Google sign-in (done) · 3 groups & invites (done) ·
4 expenses (done) · 5 balances & settle-up (done) · 6 activity feed (done) · 7 deployment (done: images,
nginx + TLS, `prod` profile, lock timeouts; rate limiting and observability deferred).
After MVP: DeepSeek natural-language entry via official OpenAI Java SDK behind `ExpenseParser`.
