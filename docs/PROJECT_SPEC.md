MOTIVIR HEALTH ENTERPRISE - ECOMMERCE BUILD PROMPT
====================================================
Paste everything below into your AI coding tool. If the tool has a size limit, paste one PHASE at a time (Section 9), always together with Sections 1 to 8.

----------------------------------------------------
1. ROLE AND GOAL
----------------------------------------------------
You are a senior full-stack engineer. Build a production-quality online store for Motivir Health Enterprise, a small marketing company in Lagos, Nigeria that sells massage products: fascial guns, electronic pulse massagers, eye massagers, foot massagers and robotic massage chairs.

Brand spelling: the company is "Motivir Health Enterprise" (Motivir, with no extra r). Use exactly this spelling in the UI, emails, docs, class names and the Java package com.motivir.store. Keep the brand name in one config constant.

Customers browse products, put them in a cart, pay in Nigerian naira (NGN) and track their orders. Admins manage products, categories, stock and orders.

Work in phases (Section 9). After each phase: run all tests, fix failures, then give me a short summary of what you built, how to run it, and anything you assumed. Do not start the next phase until the tests for the current one pass. If something in this brief is unclear or contradicts itself, ask me before guessing.

----------------------------------------------------
2. TECHNOLOGY
----------------------------------------------------
Back end : Java 21, Spring Boot 3 (Web, Data JPA, Security, Validation, Mail), Maven
Database : PostgreSQL (use Flyway for every schema change; MySQL 8 only if I ask)
Auth     : JWT bearer tokens, BCrypt password hashing, roles CUSTOMER and ADMIN
Front end: React single-page app (Vite), mobile first
Payments : Paystack hosted checkout with webhooks (put the provider behind an interface so Flutterwave can replace it)
Email    : Spring Mail over SMTP, configured by environment variables
Tests    : JUnit 5, Mockito, Spring MockMvc, Testcontainers (PostgreSQL)
Packaging: Dockerfile for the API, Docker Compose for API + PostgreSQL + front end, GitHub Actions workflow that builds and runs tests

Rules for the code:
- Layers: controller -> service -> repository. Controllers contain no business rules.
- Never expose JPA entities from controllers; use DTOs.
- Money is BigDecimal in code and NUMERIC(12,2) in the database. Currency is NGN.
- Timestamps are stored in UTC and shown to users in West Africa Time (UTC+1).
- Secrets (database password, JWT secret, payment keys, SMTP) come from environment variables, never from code. Provide a .env.example.
- All endpoints live under /api/v1. All errors use the one JSON shape in Section 7.
- Write clear names and short comments for the non-obvious rules (stock, webhook, status transitions).

----------------------------------------------------
3. DATA MODEL (9 tables; "EXT" = addition to the original ERD)
----------------------------------------------------
Use BIGINT identity primary keys.

users        id, name, email (unique, stored lower case), phone [EXT], password_hash, role (CUSTOMER|ADMIN), created_at
categories   id, name (unique)
products     id, name, description, price NUMERIC(12,2) > 0, stock INT >= 0 (also a database CHECK), image_url,
             category_id -> categories, sku (unique) [EXT], active BOOLEAN default true [EXT], version BIGINT (optimistic lock)
carts        id, user_id -> users (unique: one cart per user)
cart_items   id, cart_id -> carts (delete with cart), product_id -> products, quantity > 0, UNIQUE(cart_id, product_id)
orders       id, order_number (unique, like MHE-000123) [EXT], user_id -> users,
             status (PENDING_PAYMENT|PAID|PROCESSING|SHIPPED|DELIVERED|CANCELLED),
             total NUMERIC(12,2), shipping_fee NUMERIC(12,2) [EXT], address, delivery_state [EXT], delivery_phone [EXT], created_at
order_items  id, order_id -> orders, product_id -> products, quantity > 0, price_at_purchase NUMERIC(12,2) (never changed after creation)
payments     id, order_id -> orders, provider [EXT], provider_reference (unique), amount NUMERIC(12,2) [EXT],
             status (PENDING|SUCCESS|FAILED), paid_at (nullable, UTC) [EXT]
shipping_fees state (primary key), fee NUMERIC(12,2) [EXT]

Relationships: User 1-* Order; User 1-0..1 Cart; Category 1-* Product; Cart 1-* CartItem; Product 1-* CartItem; Order 1-* OrderItem; Product 1-* OrderItem; Order 1-* Payment.

Indexes: products(category_id, active); products(name); orders(user_id, created_at); orders(status, created_at); order_items(order_id); order_items(product_id); payments(provider_reference).

Seed data (Flyway): the 5 categories (Fascial guns, Pulse massagers, Eye massagers, Foot massagers, Robotic massage chairs), shipping fees for all 36 states and the FCT with fee 0.00 as placeholders I will edit, one admin account whose password comes from an environment variable, and a handful of sample products.

Data rules:
- Products that appear in any order are hidden (active=false), never deleted.
- A category that still has products cannot be deleted.
- A deletion request anonymises a user (name, email, phone, address) instead of removing rows.

----------------------------------------------------
4. BUSINESS RULES THAT MUST BE EXACT
----------------------------------------------------
Checkout (POST /orders) runs in ONE database transaction:
 1. Load the customer's cart; refuse if empty.
 2. For each item run an atomic conditional update:
    UPDATE products SET stock = stock - :qty WHERE id = :id AND stock >= :qty AND active = true
    If any update changes zero rows, roll back everything and return 409 INSUFFICIENT_STOCK naming the product.
 3. Read prices from the database (ignore any price sent by the client). Create the order with status PENDING_PAYMENT, items with price_at_purchase, the shipping fee for the delivery state, total = items + fee, and a unique order number.
 4. Empty the cart. Commit.

Payment:
 - POST /orders/{id}/payments creates a Payment (PENDING) and returns the provider's payment page URL.
 - The webhook verifies the provider signature on the raw body (401 if invalid), finds the Payment by reference, and is IDEMPOTENT: if already SUCCESS, return 200 and do nothing.
 - Before marking PAID, check that amount and currency equal the order's. If not, log an alert and leave the order unpaid.
 - Only the webhook may set an order to PAID. Never trust the browser's "payment succeeded" redirect.
 - On success set payment SUCCESS with paid_at, order PAID, then queue the confirmation email. On failure set payment FAILED and keep the order PENDING_PAYMENT so the customer can retry.
 - Never store card numbers.

Order status transitions (anything else returns 409 INVALID_STATUS_TRANSITION):
 PENDING_PAYMENT -> PAID (system only) | CANCELLED (customer, admin, timeout job)
 PAID -> PROCESSING | CANCELLED (admin)
 PROCESSING -> SHIPPED | CANCELLED (admin)
 SHIPPED -> DELIVERED (admin)
 DELIVERED and CANCELLED are final. Cancelling returns the reserved stock.

Timeout job: a scheduled task every few minutes cancels orders still PENDING_PAYMENT after N minutes (configurable, default 30) and returns their stock.

Cart rules: quantity never exceeds available stock; adding an existing product adds to its quantity; the cart total is computed by the server; items that became inactive or out of stock are flagged.

Security rules: customers can only see their own cart and orders (return 404 for someone else's order); every /admin endpoint requires ADMIN; login attempts are rate limited; CORS allows only the configured front-end origin.

----------------------------------------------------
5. FEATURES
----------------------------------------------------
Release 1 (build this): catalogue with categories, search, sort, pagination; register, login, profile; cart; checkout with address, phone and shipping fee; online payment; customer order history and status; admin product/category/stock/price management; admin order list, detail, status change and cancel; order confirmation email; basic admin sales report (paid revenue, order count, top products for a date range).

Later (do NOT build unless I ask): password reset, WhatsApp button, quote requests, discount codes, multiple product images, reviews, wishlist, courier tracking, installment payments.

----------------------------------------------------
6. FRONT END
----------------------------------------------------
Customer screens: Home; Product list (2 columns on phones, category filter, sort, search, pagination); Product detail (photos, price in naira like N45,000 with thousands separators, stock status, specifications, Add to cart that stays visible on phones); Cart; Checkout (single page: delivery details, review, pay); Payment result (keep checking the order until the webhook confirms, then show success or what to do); Register; Login; Profile; My orders; Order detail with a status tracker.
Admin screens: Dashboard (revenue, orders, top products); Products (searchable table, active toggle, form); Categories; Orders (filter by status and date); Order detail (customer name, phone, address, items, change status).

UI rules: works from 360 px wide; plain-language errors; loading states; inline form validation (Nigerian phone numbers accept 0 or +234); WCAG 2.1 AA contrast, visible labels, keyboard use, alt text; lazy-loaded images; destructive admin actions ask for confirmation; calm, clean look suited to health and wellness with ONE primary button colour (use a placeholder palette I can change in one file).
Logged-out visitors who open Cart, Checkout or My orders are sent to Login and returned afterwards.

----------------------------------------------------
7. API (all under /api/v1)
----------------------------------------------------
Public     POST /auth/register | POST /auth/login | GET /categories | GET /products (category, q, sort, page, size) | GET /products/{id} | GET /shipping-fees
Customer   GET,PUT /users/me | GET /cart | POST /cart/items | PUT,DELETE /cart/items/{itemId} | DELETE /cart |
           POST /orders | GET /orders | GET /orders/{id} | POST /orders/{id}/cancel | POST /orders/{id}/payments
Provider   POST /payments/webhook
Admin      GET,POST /admin/products | PUT /admin/products/{id} | PATCH /admin/products/{id}/price | PATCH /admin/products/{id}/stock |
           POST /admin/categories | PUT,DELETE /admin/categories/{id} |
           GET /admin/orders (status, from, to) | GET /admin/orders/{id} | PATCH /admin/orders/{id}/status | GET /admin/reports/sales (from, to)

Conventions: JSON; Authorization: Bearer <token>; money as numbers with two decimals; dates ISO 8601 UTC; paginated lists return {content, page, size, totalElements, totalPages}; page starts at 0, default size 20, maximum 50.
Customers see stockStatus (IN_STOCK, LOW_STOCK, OUT_OF_STOCK); only admins see exact stock.

Error shape (always): {timestamp, status, code, message, path, details:[{field, issue}]}
Codes: 400 VALIDATION_ERROR | 401 UNAUTHENTICATED | 403 FORBIDDEN | 404 NOT_FOUND | 409 EMAIL_TAKEN, INSUFFICIENT_STOCK, INVALID_STATUS_TRANSITION, CATEGORY_NOT_EMPTY | 422 PAYMENT_AMOUNT_MISMATCH | 429 RATE_LIMITED | 500 INTERNAL_ERROR (no internals in the response).

----------------------------------------------------
8. TESTS (required, not optional)
----------------------------------------------------
- Unit: cart total, status transition rules, shipping fee lookup, order number generation.
- Repository (Testcontainers 1.21.4): conditional stock update, unique email, unique cart/product pair, stock CHECK constraint.
- API (MockMvc): a customer cannot read another customer's order; admin routes refuse customers; validation errors use the error shape.
- Concurrency: two threads buy the last unit; exactly one succeeds. Two concurrent registrations with the same email: exactly one succeeds with 201, the other receives 409 EMAIL_TAKEN, exactly one account exists in PostgreSQL.
- Webhook: bad signature rejected; repeated event changes nothing; wrong amount is not marked paid; success marks PAID and queues the email.
- Timeout job: unpaid order is cancelled and stock returned.
- Aim for at least 70% coverage of service classes.
- CI guard: GitHub Actions runs Docker diagnostics and parses Surefire XML reports; fails if any required integration test class (`AuthIntegrationTest`, `SchemaMigrationIntegrationTest`, `DevSeedIntegrationTest`) is missing, has zero tests, or reports skipped/failed/errored tests. Skipped integration tests are not treated as passing.
Name tests after the rule they prove, so I can read the test list as a checklist.

----------------------------------------------------
9. PHASES
----------------------------------------------------
Phase 1  Project skeleton: Maven project, Docker Compose, Flyway migrations for all tables, seed data, health endpoint, global error handler, CI workflow. Tests pass.
Phase 2  Catalogue: categories and products (public reads, admin writes), search, sort, pagination. Tests pass.
Phase 3  Auth: register, login, JWT filter, roles, profile, login rate limiting. Implemented and hardened (P0 fixes: bounded/atomic rate limiter, duplicate-registration 409 race handling, JWT secret startup validation). Credential hardening: admin seed validation, JWT secret validator, database password validator. Tests pass locally; Testcontainers integration tests skipped without Docker and must pass in CI with zero skips.
Phase 4  Cart: all cart endpoints and rules. Tests pass.
Phase 5  Orders: checkout transaction, order lists, cancel, status transitions, shipping fees, timeout job. Tests pass, including the concurrency test.
Phase 6  Payments: provider interface, Paystack implementation with a sandbox/fake for tests, initiate endpoint, webhook, confirmation email. Tests pass.
Phase 7  Admin: order list and detail, status change, sales report, audit log of admin changes. Tests pass.
Phase 8  Front end: all customer and admin screens against the API. Include a simple end-to-end check of register -> add to cart -> checkout -> pay (sandbox) -> see PAID.
Phase 9  Hardening and docs: security review against the OWASP Top 10, README with setup and run steps, .env.example, backup notes, a list of what I must supply (Paystack keys, SMTP, domain, product photos and prices, shipping fees).

----------------------------------------------------
10. DEFINITION OF DONE
----------------------------------------------------
- docker compose up starts everything; a new developer can follow the README to a running store in under 15 minutes.
- All tests pass in CI.
- A first-time customer can register, buy a product with a sandbox card, and see the order as PAID without any manual step.
- An admin can add a product, change its stock and price, and move an order from PAID to DELIVERED.
- Nothing in the repository contains a secret.
- At the end, list every assumption you made and every item marked [TBD] that I still need to decide.

Start with Phase 1 now. Before writing code, restate in five lines what you are about to build and ask any questions you have.


# APPENDIX A — ARCHITECTURE.md

# Mortivir Health Enterprise — Architecture

> **Document status:** Initial architecture baseline  
> **Project status:** Existing codebase is being adopted from Antigravity and continued in OpenCode.  
> **Important:** This document records the agreed target architecture and the limited existing-file inventory currently known. It is not a substitute for a source-code audit. Update the “Current implementation” sections only after inspecting the actual code and running the tests.

## 1. Project overview

Mortivir Health Enterprise is an ecommerce application for a Lagos, Nigeria-based business selling massage and wellness equipment, including fascia guns, electronic pulse massagers, eye and foot massagers, and robotic massage chairs.

The application will support:

- Public product and category browsing.
- Customer registration, authentication, and profile management.
- Shopping carts and checkout.
- Orders, payments, and order tracking.
- Administrative management of products, categories, inventory, and orders.
- Basic sales reporting.

The storefront and API will use Nigerian naira (NGN). Persist timestamps in UTC and present local times in West Africa Time (WAT, UTC+1).

## 2. Technology baseline

| Area | Selected technology |
|---|---|
| Backend language | Java 21 |
| Backend framework | Spring Boot 3 |
| Build | Maven |
| API | Spring Web, REST, JSON |
| Persistence | Spring Data JPA / Hibernate |
| Database | PostgreSQL |
| Schema migrations | Flyway |
| Authentication | Spring Security, JWT bearer tokens |
| Password hashing | BCrypt |
| Validation | Jakarta Bean Validation |
| Frontend | React with Vite |
| Payments | Paystack hosted checkout, behind a provider abstraction |
| Email | Spring Mail |
| Backend tests | JUnit 5, Mockito, Spring MockMvc |
| Database integration tests | Testcontainers PostgreSQL |
| Containers | Docker and Docker Compose |
| CI | GitHub Actions |

MySQL is not the selected database. Use it only if the project owner explicitly changes this decision.

## 3. High-level system architecture

```mermaid
flowchart TD
    Customer[Customer browser] --> Web[React + Vite storefront]
    Admin[Admin browser] --> Web
    Web -->|HTTPS / JSON /api/v1| API[Spring Boot REST API]
    API --> Security[Spring Security + JWT]
    API --> Services[Application services]
    Services --> Repositories[Spring Data JPA repositories]
    Repositories --> DB[(PostgreSQL)]
    API --> Paystack[Paystack hosted checkout]
    Paystack -->|Signed webhook| API
    Services --> Mail[SMTP email service]
    Services --> Scheduler[Scheduled order timeout task]
```

### Backend request flow

Use a layered architecture:

```text
HTTP request
    |
    v
Controller
    |
    v
Service
    |
    v
Repository
    |
    v
PostgreSQL
```

- **Controllers** handle HTTP concerns, request binding, validation entry points, and response status codes.
- **Services** implement business rules and coordinate transactions.
- **Repositories** handle persistence and database queries.
- **DTOs** define API request and response shapes.
- **JPA entities** remain internal to the persistence layer and must not be returned directly from controllers.

Do not put business logic in controllers or expose JPA entities through the API.

## 4. Suggested backend package boundaries

Keep the existing package naming and structure where possible. The following is a logical guide, not an instruction to move existing classes without review.

```text
com.motivir.store
├── bootstrap/       # Seed and startup tasks
├── common/          # Shared errors, pagination, API response utilities
├── config/          # Application and framework configuration
├── security/        # JWT, authentication, authorization
├── auth/            # Registration and login
├── user/            # Customer profile
├── catalogue/       # Categories and products
├── cart/             # Cart and cart items
├── order/            # Checkout, orders, order items, status transitions
├── payment/          # Payment provider abstraction, Paystack, webhooks
├── shipping/         # Shipping fees and delivery information
├── notification/     # Email notifications
├── admin/            # Administrative operations and reporting
└── health/           # Health endpoint
```

Correct package spelling should follow the actual existing source tree. Do not rename packages simply to match this illustrative layout.

## 5. Data architecture

The database is PostgreSQL. All schema changes must be introduced through Flyway migrations. Do not rely on Hibernate schema auto-update in deployed environments.

### Core entities and relationships

```mermaid
erDiagram
    USERS ||--o| CARTS : owns
    USERS ||--o{ ORDERS : places
    CATEGORIES ||--o{ PRODUCTS : contains
    CARTS ||--o{ CART_ITEMS : contains
    PRODUCTS ||--o{ CART_ITEMS : referenced_by
    ORDERS ||--|{ ORDER_ITEMS : contains
    PRODUCTS ||--o{ ORDER_ITEMS : purchased_as
    ORDERS ||--o{ PAYMENTS : has
    SHIPPING_FEES ||--o{ ORDERS : determines_fee
```

### Tables

| Table | Purpose |
|---|---|
| `users` | Customer and administrator accounts |
| `categories` | Product categories |
| `products` | Product catalogue, prices, stock, SKU, active flag, version |
| `carts` | One cart per customer |
| `cart_items` | Products and quantities in a cart |
| `orders` | Checkout, delivery details, totals, and order status |
| `order_items` | Purchased product snapshots and purchase-time prices |
| `payments` | Payment provider references, amounts, and payment status |
| `shipping_fees` | Delivery fee per Nigerian state / FCT |

### Important persistence rules

- Product prices and order monetary values use `NUMERIC(12,2)` and Java `BigDecimal`.
- Product price must be greater than zero.
- Product stock must be zero or greater.
- Product stock changes must be protected against concurrent checkout.
- Email addresses are stored in normalized lowercase form and are unique.
- Cart quantity must be greater than zero; a cart cannot contain duplicate rows for the same product.
- `price_at_purchase` is a snapshot and must not change when the catalogue price changes.
- Products referenced by past orders are deactivated (`active=false`) rather than physically deleted.
- A category containing products cannot be deleted.
- User deletion should anonymize user data rather than break order history.
- Use optimistic locking for product updates where appropriate.
- Add the indexes specified in the project requirements for catalogue, orders, order items, and payment references.

## 6. API conventions

All API routes are under:

```text
/api/v1
```

Use JSON request and response bodies and bearer-token authentication for protected endpoints.

### Response conventions

- Pagination is zero-based.
- Default page size: 20.
- Maximum page size: 50.
- Paginated response shape:

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

- Money is represented as a numeric value with two decimal places.
- Timestamps are ISO-8601 UTC values.
- Customers receive an appropriate stock-availability status; administrators may receive exact stock quantities.

### Error response

Use one consistent error shape:

```json
{
  "timestamp": "2026-01-01T12:00:00Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "The request contains invalid fields.",
  "path": "/api/v1/example",
  "details": [
    {
      "field": "name",
      "issue": "must not be blank"
    }
  ]
}
```

Do not expose stack traces, SQL details, secrets, or internal exception messages to API clients.

## 7. Main business workflows

### Checkout and stock reservation

Checkout must run as a database transaction:

1. Load the authenticated customer's cart and reject an empty cart.
2. For each cart line, conditionally decrement stock only if sufficient stock remains and the product is active.
3. If any stock update affects zero rows, roll back the entire checkout and return `409 INSUFFICIENT_STOCK`, identifying the affected product.
4. Read prices from the database; never trust prices supplied by the browser.
5. Calculate item totals and the delivery fee from the selected state.
6. Create a `PENDING_PAYMENT` order and immutable order-item price snapshots.
7. Empty the cart and commit.

The conditional stock update should be equivalent to:

```sql
UPDATE products
SET stock = stock - :quantity
WHERE id = :productId
  AND stock >= :quantity
  AND active = TRUE;
```

### Payments

- Create a pending payment and request a hosted checkout URL from the configured provider.
- Keep provider-specific code behind a payment-provider interface so another provider can be added later.
- Verify the provider's webhook signature against the raw request body.
- Treat webhook processing as idempotent.
- Verify amount and currency before marking an order paid.
- Only a verified webhook can mark an order as `PAID`; never trust the browser redirect as proof of payment.
- Never store card numbers or other card credentials.
- A failed payment leaves the order eligible for retry unless another business rule cancels it.

### Order status transitions

```mermaid
stateDiagram-v2
    [*] --> PENDING_PAYMENT
    PENDING_PAYMENT --> PAID: verified payment webhook
    PENDING_PAYMENT --> CANCELLED: customer, admin, or timeout
    PAID --> PROCESSING: admin
    PAID --> CANCELLED: admin
    PROCESSING --> SHIPPED: admin
    PROCESSING --> CANCELLED: admin
    SHIPPED --> DELIVERED: admin
    DELIVERED --> [*]
    CANCELLED --> [*]
```

- `DELIVERED` and `CANCELLED` are final states.
- Cancellation of an order with reserved stock must restore the stock exactly once.
- A scheduled task cancels expired `PENDING_PAYMENT` orders after a configurable timeout (default 30 minutes) and restores stock.
- Enforce transitions in the service layer, not only in the UI.

## 8. Security architecture

- Public endpoints are limited to registration, login, public catalogue, and shipping-fee reads.
- Customers can access only their own cart, profile, and orders. Return `404` when a customer attempts to access another customer's order.
- Administrative endpoints require the `ADMIN` role.
- Use BCrypt for password hashing and JWT bearer tokens for API authentication.
- Apply login rate limiting.
- Restrict CORS to the configured frontend origin.
- Read secrets from environment variables or a secure deployment secret store.
- Commit `.env.example` with placeholders only; never commit `.env`, credentials, private keys, or real API secrets.
- Do not log passwords, tokens, payment secrets, or card information.

## 9. Frontend architecture

The frontend is a mobile-first React single-page application built with Vite.

### Customer screens

- Home
- Product listing with search, category filters, sorting, and pagination
- Product details
- Cart
- Checkout
- Payment result / payment status
- Registration and login
- Customer profile
- Order history
- Order details and status tracker

### Admin screens

- Dashboard and basic sales report
- Product management
- Category management
- Order list and order details
- Order status management

### UI requirements

- Support viewport widths from 360px upward.
- Use plain-language validation and error messages.
- Include loading, empty, and error states.
- Validate Nigerian phone numbers in accepted `0...` and `+234...` formats.
- Follow WCAG 2.1 AA accessibility practices, including keyboard access and image alt text.
- Lazy-load images where appropriate.
- Confirm destructive actions.
- Use a calm wellness-oriented visual style and one configurable primary button color.
- Redirect unauthenticated users to login and return them to their intended destination after login.

## 10. External integrations and operations

- **Paystack:** hosted checkout and signed webhooks. Use test/sandbox credentials during development.
- **SMTP:** send order/payment confirmation emails using environment-configured settings.
- **Docker Compose:** run the API, PostgreSQL, and frontend for local development.
- **GitHub Actions:** build and test the project on pushes and pull requests.
- **Health endpoint:** expose application health suitable for local and deployment checks.

## 11. Testing strategy

Tests should verify business rules, not merely implementation details.

| Test level | Required coverage |
|---|---|
| Unit | Cart totals, order status transitions, shipping-fee lookup, order-number generation |
| Repository integration | Conditional stock decrement, unique email, unique cart/product pair, stock constraints |
| MVC/API | Customer cannot read another customer's order; customer cannot access admin routes; standard validation error response |
| Concurrency | Two buyers competing for the last unit: exactly one checkout succeeds |
| Webhook | Invalid signature, idempotent repeat, wrong amount not paid, successful payment updates order and queues email |
| Scheduled task | Expired pending orders are cancelled and reserved stock is restored |
| Frontend / end-to-end | Register → browse → add to cart → checkout → sandbox payment → webhook-confirmed paid order |

Aim for at least 70% service-layer test coverage. The project is not considered complete merely because it compiles; required tests must pass.

## 12. Delivery phases

1. **Skeleton:** Maven project, Docker Compose, Flyway schema, seed data, health endpoint, global error handling, CI.
2. **Catalogue:** public categories/products, admin catalogue writes, search, sorting, pagination.
3. **Authentication:** registration, login, JWT, roles, profile, rate limiting.
4. **Cart:** cart retrieval and item add/update/remove/clear.
5. **Orders:** transactional checkout, order history, cancellation, status transitions, shipping fees, timeout handling, concurrency test.
6. **Payments:** provider abstraction, Paystack integration, webhook verification/idempotency, email.
7. **Admin operations:** order management, reporting, audit support.
8. **Frontend:** customer and admin screens plus end-to-end purchase flow.
9. **Hardening:** security review, documentation, operational notes, backups, and production readiness.

Complete and test each phase before moving to the next. Do not implement later-release features unless explicitly requested.

## 13. Current implementation — requires verification

The following filenames were present in a previously supplied backend file listing:

- `MotivirStoreApplication.java`
- `HealthController.java`
- `SecurityConfig.java`
- `AppProperties.java`
- Catalogue controllers, domain classes, DTOs, repositories, and services
- Shared API error and pagination classes
- Bootstrap runners for admin seed data and shipping-fee warnings
- Flyway migrations `V1__init_schema.sql`, `V2__seed_categories_and_shipping_fees.sql`, and a development `V3__seed_sample_products.sql`
- Tests for bootstrap runners, global exception handling, health, development seed data, and schema migration

This inventory is based on filenames only. It does **not** prove that the corresponding features are complete, secure, or passing tests. Authentication, cart, order, payment, frontend, Docker, and CI implementation status must be established by inspecting the repository.

## 14. Architecture decision rules for future work

1. Inspect existing code before changing it.
2. Preserve established package names, classes, and working behavior unless a change is necessary and approved.
3. Do not regenerate the project or replace working modules.
4. Do not introduce duplicate classes, entities, migrations, or configuration.
5. Use Flyway for database changes; do not edit an already-applied migration in a way that breaks existing environments.
6. Write or update tests for every business rule changed.
7. Run relevant tests after each implementation task and report exact results.
8. Do not begin the next delivery phase until the current phase passes and the project owner approves.
9. Record assumptions and unresolved decisions instead of silently inventing business rules.
10. Keep credentials and environment-specific configuration out of version control.


# APPENDIX B — DEVELOPMENT_PROGRESS.md

# Mortivir Health Enterprise — Development Progress

> **Purpose:** Living record of implementation decisions, completed work, test results, blockers, and next steps.  
> **Last updated:** 2026-12-09  
> **Current working approach:** Continue the existing Antigravity-generated project in VS Code using OpenCode. Audit before making further code changes.

## 1. Project status

**Overall status:** In progress — existing codebase requires a structured audit.

**Current phase:** Not yet confirmed. The project has an existing backend catalogue and foundational code according to a previously supplied file listing, but the full source and test results have not yet been audited in this workflow.

**Immediate next action:** Run a read-only repository audit with OpenCode. Do not start implementing the next feature until the audit report has been reviewed and the next task approved.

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
| 1 | Project skeleton, database migrations, seed data, health, error handling, CI | Needs verification | Foundation-related source files and migrations were listed. Build, Docker, CI, and tests have not yet been verified here. |
| 2 | Product and category catalogue | Needs verification | Catalogue controllers, services, repositories, DTOs, and domain classes were listed. Verify behavior and tests. |
| 3 | Registration, login, JWT, roles, profile, rate limiting | Not verified | No auth implementation was identified in the supplied backend file listing. Search the full project before concluding it is absent. |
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
| Repository structure | Pending | |
| Maven build | Pending | |
| Backend unit tests | Pending | |
| Backend integration tests | Pending | |
| Flyway migrations | Pending | |
| PostgreSQL connectivity | Pending | |
| Docker Compose | Pending | |
| Frontend build | Pending | |
| GitHub Actions / CI | Pending | |
| Secret/configuration review | Pending | |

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

No implementation tasks have been verified in this progress log yet. Add the first entry after the repository audit and approval of the next task.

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
