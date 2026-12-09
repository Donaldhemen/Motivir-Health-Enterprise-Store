# Mortivir Health Enterprise — Development Progress

> **Purpose:** Living record of implementation decisions, completed work, test results, blockers, and next steps.  
> **Last updated:** 2026-12-09  
> **Current working approach:** Continue the existing Antigravity-generated project in VS Code using OpenCode. Audit before making further code changes.

## 1. Project status

**Overall status:** In progress — Phases 1 (skeleton) and 2 (catalogue) complete; Phase 3 (authentication) P0 hardening applied and locally tested.

**Current phase:** Phase 3 — Authentication is **complete pending final verification; not production-ready**. The four P0 review findings are fixed and the local suite passes, but the Testcontainers integration tests are skipped locally and must pass in CI, and P1/P2 security items remain open.

**Immediate next action:** Run final verification (including CI with Docker) and await approval to begin Phase 4 (Shopping cart). Do not start Phase 4 until approved.

## 2. Project decisions

| Area | Decision |
|---|---|
| Business | Mortivir Health Enterprise, ecommerce for massage and wellness products |
| Market / currency | Nigeria / NGN |
| Backend | Java 21, Spring Boot 3, Maven |
| Database | PostgreSQL |
| Database migrations | Flyway |
| Frontend | React + Vite |
| Authentication | Spring Security, JWT, BCrypt |
| Payments | Paystack hosted checkout and verified webhooks |
| Email | Spring Mail / SMTP |
| Testing | JUnit 5, Mockito, MockMvc, Testcontainers PostgreSQL |
| Containers / CI | Docker Compose and GitHub Actions |
| API base path | `/api/v1` |
| Time handling | Store UTC; display WAT (UTC+1) |

Refer to `ARCHITECTURE.md` for the fuller architecture and business rules.

## 3. Existing files identified so far

A previous inventory of `backend/src` showed the following areas.

### Application foundation

- `MotivirStoreApplication.java`
- `bootstrap/AdminSeedRunner.java`
- `bootstrap/ShippingFeeStartupWarningRunner.java`
- `config/AppProperties.java`
- `config/SecurityConfig.java`
- `health/HealthController.java`

### Catalogue

- Controllers: `AdminCategoryController`, `CategoryController`, `ProductController`
- Domain: `Category`, `Product`, `StockStatus`
- DTOs: `AdminProductRequest`, `AdminProductResponse`, `CategoryRequest`, `CategoryResponse`, `ProductResponse`, `UpdateProductPriceRequest`, `UpdateProductStockRequest`
- Repositories: `CategoryRepository`, `ProductRepository`, `ProductSpecifications`
- Services: `CategoryService`, `ProductService`

### Authentication and users

- Controllers: `AuthController`, `UserController`
- Domain: `Role`, `User`
- DTOs: `RegisterRequest`, `LoginRequest`, `AuthResponse`, `UserProfileResponse`, `UpdateProfileRequest`
- Repositories: `UserRepository`
- Security: `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, `UserPrincipal`, `LoginRateLimiter`
- Services: `AuthService`, `UserService`
- Config: `JwtProperties`

### Shared API support

- `PageResponse`
- `ApiErrorResponse`
- `ApiException`
- `ErrorCode`
- `ErrorDetail`
- `GlobalExceptionHandler`

### Database migrations

- `common/V1__init_schema.sql`
- `common/V2__seed_categories_and_shipping_fees.sql`
- `dev/V3__seed_sample_products.sql`

### Tests

- `AdminSeedRunnerTest`
- `ShippingFeeStartupWarningRunnerTest`
- `GlobalExceptionHandlerTest`
- `HealthControllerTest`
- `DevSeedIntegrationTest`
- `SchemaMigrationIntegrationTest`

**Caution:** This is a filename inventory, not a verified feature-completion report. Inspect implementation and test output before marking any item complete.

## 4. Phase tracker

Use the status values `Not started`, `In progress`, `Blocked`, `Needs verification`, and `Complete`.

| Phase | Scope | Current status | Evidence / notes |
|---|---|---|---|
| 1 | Project skeleton, database migrations, seed data, health, error handling, CI | Complete (Docker verification pending) | Build and 54-test suite pass. Flyway `V1`–`V3`, health endpoint, global error handler, bootstrap runners, and CI workflow verified. Testcontainers schema/seed tests skip locally without Docker. |
| 2 | Product and category catalogue | Complete | Public categories/products, admin category CRUD, admin product CRUD (including `AdminProductController`), search, sort, pagination, stock/price updates, and hide-instead-of-delete all implemented. 41 catalogue tests added and passing. |
| 3 | Registration, login, JWT, roles, profile, rate limiting | Complete pending final verification (not production-ready) | `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `GET/PUT /api/v1/users/me`; JWT HS256, BCrypt, CUSTOMER/ADMIN roles, stateless security filter. P0 hardening: bounded/atomic login limiter, duplicate-registration `409` race handling, startup JWT secret validation. 104 tests run / 98 pass / 6 Testcontainers tests skip without Docker. P1/P2 hardening remains open. |
| 4 | Shopping cart | Not verified | No cart implementation was identified in the supplied listing. Search the full project. |
| 5 | Orders, transactional checkout, stock reservation, shipping, cancellation, timeout | Not verified | No order implementation was identified in the supplied listing. Search the full project. |
| 6 | Paystack, payment provider abstraction, webhooks, confirmation email | Not verified | No payment implementation was identified in the supplied listing. Search the full project. |
| 7 | Admin order management and sales reports | Not verified | Admin catalogue-related files were listed; order administration/reporting remains unverified. |
| 8 | React frontend and end-to-end purchase flow | Not verified | Frontend status has not been inspected. |
| 9 | Security hardening, documentation, deployment readiness | Not started / needs audit | Requires a full-project review after feature implementation. |

Do not mark a phase complete until its acceptance criteria and relevant tests pass.

## 5. Immediate audit checklist

The first OpenCode task should be read-only.

- [ ] Inspect the repository tree and identify backend and frontend modules.
- [ ] Read `pom.xml` and all relevant Maven profiles/dependencies.
- [ ] Inspect application configuration files and environment-variable usage.
- [ ] Inspect all Java source files and existing tests.
- [ ] Inspect every Flyway migration and determine the current schema.
- [ ] Inspect frontend package files and source, if present.
- [ ] Inspect Dockerfiles, Compose files, and GitHub Actions workflows, if present.
- [ ] Check for secrets or real credentials accidentally committed; do not print secret values.
- [ ] Run the existing test suite if the local environment permits.
- [ ] Report build/test failures separately from missing external services or environment configuration.
- [ ] Identify completed, incomplete, missing, risky, and duplicated implementation.
- [ ] Recommend one small next implementation task.
- [ ] Make no source changes during this audit.

## 6. Audit results

Fill this section after the first OpenCode audit.

| Check | Result | Details |
|---|---|---|
| Repository structure | Pass | Backend Spring Boot modules present; frontend is a static placeholder (Phase 8 not started). |
| Maven build | Pass | `./mvnw test -B` compiles 50 main + 22 test sources. |
| Backend unit tests | Pass | 98 unit/MVC tests pass (catalogue, health, error handling, bootstrap, auth, user, JWT secret validation). |
| Backend integration tests | Skipped locally | 6 Testcontainers tests skipped: Docker unavailable (`/var/run/docker.sock` missing). |
| Flyway migrations | Pass | `V1` schema, `V2` categories/shipping fees, `V3` dev sample products reviewed. |
| PostgreSQL connectivity | Not verified locally | Requires Docker/PostgreSQL; covered by skipped Testcontainers tests. |
| Docker Compose | Not verified | `docker` is not installed in the audit environment. |
| Frontend build | Not applicable | No React/Vite app yet (placeholder only). |
| GitHub Actions / CI | Pass (static review) | `.github/workflows/ci.yml` runs `./mvnw -B verify` for backend. |
| Secret/configuration review | Pass | No secrets committed; `.env.example` contains placeholders only. |

### Commands and environment used

Record the exact commands, relevant environment requirements, and date when the audit is performed. Do not paste passwords, tokens, or secret values into this file.

## 7. Implementation log

Add a new entry after each approved task.

### Entry template

```markdown
### YYYY-MM-DD — Short task title

**Phase:**
**Goal:**
**Files changed:**
- 

**Implementation:**
- 

**Tests run:**
- Command:
- Result:

**Decisions / assumptions:**
- 

**Known issues / blockers:**
- 

**Next approved task:**
- 
```

### Existing progress entries

### 2026-12-09 — Phase 2 catalogue completion

**Phase:** Phase 2 — Catalogue
**Goal:** Add the missing admin product API, fix a redundant category JOIN, and add catalogue tests.

**Files changed:**
- `backend/src/main/java/com/motivir/store/catalogue/controller/AdminProductController.java` (new)
- `backend/src/main/java/com/motivir/store/catalogue/repository/ProductSpecifications.java` (JOIN fix)
- `backend/src/test/java/com/motivir/store/catalogue/domain/StockStatusTest.java` (new)
- `backend/src/test/java/com/motivir/store/catalogue/service/CategoryServiceTest.java` (new)
- `backend/src/test/java/com/motivir/store/catalogue/service/ProductServiceTest.java` (new)
- `backend/src/test/java/com/motivir/store/catalogue/repository/ProductSpecificationsTest.java` (new)
- `backend/src/test/java/com/motivir/store/catalogue/controller/CategoryControllerTest.java` (new)
- `backend/src/test/java/com/motivir/store/catalogue/controller/AdminCategoryControllerTest.java` (new)
- `backend/src/test/java/com/motivir/store/catalogue/controller/ProductControllerTest.java` (new)
- `backend/src/test/java/com/motivir/store/catalogue/controller/AdminProductControllerTest.java` (new)

**Implementation:**
- Added `AdminProductController` exposing `GET/POST /api/v1/admin/products`, `PUT /{id}`, `PATCH /{id}/price`, `PATCH /{id}/stock`, and `DELETE /{id}`, delegating to the existing `ProductService` and DTOs. Secured by the existing `/api/v1/admin/**` rule.
- Fixed `ProductSpecifications.withFilter` so a non-count query reuses the `category` fetch join instead of adding a second `INNER JOIN` when a category filter is applied.

**Tests run:**
- Command: `./mvnw test -B` (from `backend/`)
- Result: **BUILD SUCCESS** — Tests run: 54, Failures: 0, Errors: 0, Skipped: 3.
- Skipped: `SchemaMigrationIntegrationTest` (2) and `DevSeedIntegrationTest` (1) — Testcontainers require Docker, which is not installed in this environment.

**Decisions / assumptions:**
- Admin product endpoints reuse existing service methods without changing behaviour or signatures.
- Catalogue tests use Mockito/AssertJ and `@WebMvcTest` (no new dependencies, no database required).

**Known issues / blockers:**
- Testcontainers integration tests remain unverified locally until Docker is available (CI on `ubuntu-latest` provides Docker).
- Pre-existing, out-of-scope items remain: corrupted `.gitignore` lines, CORS default mismatch (`5173` vs `3000`), and unbound `app.jwt`/`app.order`/`app.payment`/`app.mail` properties (to be addressed in their respective phases).

**Next approved task:**
- Awaiting approval to begin Phase 3 (Authentication).

### 2026-12-09 — Phase 3 authentication

**Phase:** Phase 3 — Registration, login, JWT, roles, profile, rate limiting
**Goal:** Implement customer registration, login, stateless JWT authentication, role-based authorization, current-user profile endpoints, and login rate limiting without changing the database schema.

**Files changed:**
- `backend/pom.xml` (added `jjwt-api`, `jjwt-impl`, `jjwt-jackson` 0.12.6)
- `backend/src/main/java/com/motivir/store/config/JwtProperties.java` (new)
- `backend/src/main/java/com/motivir/store/config/SecurityConfig.java` (JWT filter, stateless auth, auth endpoints permitted)
- `backend/src/main/java/com/motivir/store/user/domain/Role.java`, `user/domain/User.java` (new)
- `backend/src/main/java/com/motivir/store/user/repository/UserRepository.java` (new)
- `backend/src/main/java/com/motivir/store/user/dto/UserProfileResponse.java`, `user/dto/UpdateProfileRequest.java` (new)
- `backend/src/main/java/com/motivir/store/user/service/UserService.java`, `user/controller/UserController.java` (new)
- `backend/src/main/java/com/motivir/store/security/JwtService.java`, `JwtAuthenticationFilter.java`, `CustomUserDetailsService.java`, `UserPrincipal.java`, `LoginRateLimiter.java` (new)
- `backend/src/main/java/com/motivir/store/auth/dto/RegisterRequest.java`, `LoginRequest.java`, `AuthResponse.java` (new)
- `backend/src/main/java/com/motivir/store/auth/service/AuthService.java`, `auth/controller/AuthController.java` (new)
- `backend/src/test/java/com/motivir/store/security/JwtServiceTest.java`, `security/LoginRateLimiterTest.java` (new)
- `backend/src/test/java/com/motivir/store/auth/service/AuthServiceTest.java`, `auth/controller/AuthControllerTest.java`, `auth/AuthIntegrationTest.java` (new)
- `backend/src/test/java/com/motivir/store/user/service/UserServiceTest.java`, `user/controller/UserControllerTest.java` (new)
- Existing `@WebMvcTest` classes updated with `@MockitoBean JwtService`/`UserDetailsService`: `HealthControllerTest`, `CategoryControllerTest`, `AdminCategoryControllerTest`, `ProductControllerTest`, `AdminProductControllerTest`

**Implementation:**
- Added `POST /api/v1/auth/register` (201) and `POST /api/v1/auth/login` (200), returning a JWT plus a safe `UserProfileResponse`.
- Added `GET`/`PUT /api/v1/users/me` for the authenticated user (email from the security context).
- Passwords hashed with BCrypt; roles `CUSTOMER` and `ADMIN`; `/api/v1/admin/**` requires `ADMIN`.
- Stateless Spring Security: `JwtAuthenticationFilter` validates the bearer token before `UsernamePasswordAuthenticationFilter`; form login, HTTP Basic, and logout disabled.
- `LoginRateLimiter` blocks after 5 failed attempts per normalized email in a rolling 15-minute window (429 `RATE_LIMITED`).
- JWT secret comes from `app.jwt.secret` (`JWT_SECRET`); startup validation was added in the P0 hardening entry below.

**Tests run:**
- Command: `./mvnw test -B` (from `backend/`)
- Result: **BUILD SUCCESS** — Tests run: 88, Failures: 0, Errors: 0, Skipped: 6.
- Added 34 auth/user tests across JWT, rate limiter, auth service, user service, and MockMvc controller slices.
- Skipped: `SchemaMigrationIntegrationTest` (2), `DevSeedIntegrationTest` (1), `AuthIntegrationTest` (3) — Testcontainers require Docker, unavailable locally.

**Decisions / assumptions:**
- No database migration was added: the existing `V1` `users` table already has `email`, `password_hash`, `role`, and `created_at`.
- Validation lives on request DTOs; errors reuse the existing `GlobalExceptionHandler` envelope.
- Login responses deliberately do not reveal whether the email exists.

**Known issues / blockers:**
- Docker is unavailable locally, so the end-to-end auth integration tests are skipped; they will run in CI.
- `DELETE /api/v1/admin/products/{id}` can still fail if the product is referenced by `cart_items`/`order_items`; this FK concern belongs to the cart/order phases.
- Pre-existing out-of-scope items remain: corrupted `.gitignore` lines, CORS default mismatch (`5173` vs `3000`), and unbound non-auth `app.*` properties.

**Next approved task:**
- Awaiting approval to begin Phase 4 (Shopping cart).

### 2026-12-09 — Phase 3 P0 security hardening

**Phase:** Phase 3 — Authentication (P0 review fixes only; Phase 4 not started)
**Goal:** Fix the four P0 findings from the read-only Phase 3 review without implementing P1/P2 items.

**Files changed:**
- `backend/src/main/java/com/motivir/store/security/LoginRateLimiter.java` (bounded, atomic limiter)
- `backend/src/main/java/com/motivir/store/auth/service/AuthService.java` (atomic attempt registration; unique-violation mapping)
- `backend/src/main/java/com/motivir/store/config/JwtSecretValidator.java` (new startup validator)
- `backend/src/test/java/com/motivir/store/security/LoginRateLimiterTest.java` (expanded)
- `backend/src/test/java/com/motivir/store/auth/service/AuthServiceTest.java` (unique-violation tests)
- `backend/src/test/java/com/motivir/store/config/JwtSecretValidatorTest.java` (new)

**Implementation:**
- **Rate-limiter memory:** the map is a bounded access-order `LinkedHashMap` (default 10,000 keys); the least recently used key is evicted when the cap is reached, and each key’s deque is pruned on every attempt. Unknown emails can no longer grow memory without bound.
- **Atomic rate limiting:** a single synchronized `registerAttempt(key)` checks the rolling window and records the attempt in one operation. `AuthService.login` calls it before verification and `reset`s on success, so concurrent requests cannot exceed five attempts per 15-minute window. Documented as single-JVM, not distributed.
- **Duplicate registration race:** the fast `existsByEmailIgnoreCase` check is retained, but save now uses `saveAndFlush`; a `DataIntegrityViolationException` whose cause has SQLState `23505` is translated to `409 EMAIL_TAKEN`. Other integrity violations are rethrown. The `V1` unique constraint is unchanged.
- **JWT startup validation:** new `JwtSecretValidator` runs at startup; a present secret must be at least 32 bytes with at least 8 distinct characters. Missing or placeholder secrets fail startup unless the `dev` or `test` profile is active (the default profile is treated as protected); in `dev`/`test` they only warn. The secret is never logged; operators are told to run `openssl rand -base64 48`.

**Tests run:**
- Command: `./mvnw test -B` (from `backend/`)
- Result: **BUILD SUCCESS** — Tests run: 104, Failures: 0, Errors: 0, Skipped: 6 (98 executed).
- Added/expanded: `LoginRateLimiterTest` (7 tests, including concurrency, window expiry and bounded capacity), `AuthServiceTest` (+2 unique-violation tests), `JwtSecretValidatorTest` (11 tests).
- Skipped: `SchemaMigrationIntegrationTest` (2), `DevSeedIntegrationTest` (1), `AuthIntegrationTest` (3) — Testcontainers require Docker, unavailable locally.

**Decisions / assumptions:**
- The 10,000-key cap and 8-distinct-character check are pragmatic bounds, not a formal entropy test; operators must still generate random secrets.
- `registerAttempt` records the attempt before credential verification and `reset` clears it on success; the effective limit remains five failed attempts per rolling 15 minutes.
- Missing/placeholder secrets are allowed only when the `dev` or `test` profile is active so local development and tests can boot; the default profile is treated as protected.

**Known limitations / remaining concerns (P1/P2, not fixed):**
- Rate limiting is in-memory, per-JVM and per-email; no shared store, no per-IP/global throttle.
- Account-lockout DoS (correct password returns `429` while locked) and login timing enumeration remain.
- No token revocation/logout; default token lifetime is 24 hours.
- BCrypt’s 72-byte limit versus the 72-character DTO cap; login has no maximum password length.
- Startup validation is heuristic (length, distinct characters, placeholder markers), not proof of cryptographic randomness.
- `AuthIntegrationTest` is unverified locally; CI must run it with Docker.
- Pre-existing items remain: corrupted `.gitignore`, CORS default mismatch (`5173` vs `3000`), and the future `/api/v1/shipping-fees` public matcher.

**Verification status:**
- Phase 3 is **not production-ready**. P0 fixes are complete and locally tested; final verification requires a green CI run including the Testcontainers suites and project-owner approval.

**Next approved task:**
- Final verification; await approval to begin Phase 4 (Shopping cart). Do not start Phase 4 yet.

## 8. Known constraints and rules

- Work in the existing project; do not regenerate it.
- Preserve working classes, package structure, and tests.
- Follow controller → service → repository layering.
- Use DTOs at API boundaries; do not expose JPA entities.
- Use `BigDecimal` for money and PostgreSQL `NUMERIC(12,2)` for monetary columns.
- Store timestamps in UTC.
- Use Flyway for schema changes.
- Keep secrets in environment variables; commit placeholders only in `.env.example`.
- Use database-backed conditional stock updates to prevent overselling.
- Verify payment webhooks and make webhook handling idempotent.
- Never mark an order paid from a browser redirect.
- Test each business rule and report actual test results.
- Finish and verify each phase before starting the next.
- Do not build deferred features unless explicitly requested.

## 9. Deferred features

These are intentionally outside the first release unless the project owner later requests them:

- Password reset
- WhatsApp button
- Quote requests
- Discount codes
- Multiple product images
- Product reviews
- Wishlist
- Courier tracking integration
- Installment payments

## 10. Open decisions / external dependencies

Confirm or supply these before production launch:

- [ ] Final product catalogue, descriptions, SKUs, prices, and stock.
- [ ] Product photographs and image hosting.
- [ ] Shipping fee for each of Nigeria's 36 states and the FCT.
- [ ] Paystack business account and production API credentials.
- [ ] SMTP provider and production email credentials.
- [ ] Production domain and hosting environment.
- [ ] Production database hosting, backup, and restore procedure.
- [ ] Final admin account setup and secure password provisioning.

Never place live credentials in this document or in source control.

## 11. Definition of done

The project is ready for its first production release only when:

- [ ] `docker compose up` starts the required services successfully.
- [ ] A new developer can run the project using the documented setup in under 15 minutes.
- [ ] Required tests pass locally and in CI.
- [ ] A customer can complete a sandbox purchase and the verified webhook marks the order as paid.
- [ ] An administrator can manage products, categories, stock, and orders.
- [ ] No secrets are committed to the repository.
- [ ] `.env.example` and setup documentation are accurate.
- [ ] Deployment, backup, and restore notes exist.
- [ ] Remaining assumptions and external dependencies are documented.
