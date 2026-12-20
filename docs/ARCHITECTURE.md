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
- Read secrets from environment variables or a secure deployment deployment secret store.
- Commit `.env.example` with placeholders only; never commit `.env`, credentials, private keys, or real API secrets.
- Do not log passwords, tokens, payment secrets, or card information.
- Startup credential validators reject missing, placeholder, or weak values in production/staging/default profiles:
  - `JwtSecretValidator` — JWT secret (min 32 bytes, 8 distinct chars, placeholder detection)
  - `AdminSeedRunner` — admin email/password (min 16 chars, 8 distinct chars, 3/4 character classes, placeholder detection)
  - `DatabasePasswordValidator` — database password (same policy as admin password)
- Dev/test profiles allow placeholders with warnings for local convenience; prod/staging/default fail fast.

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
- **GitHub Actions:** build and test the project on pushes and pull requests. Includes Docker diagnostics and an integration-test skip guard that fails CI if required Testcontainers classes are missing, have zero tests, or report skipped/failed/errored tests.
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

## 13. Current implementation

The following backend modules are implemented:

### Application foundation
- `MotivirStoreApplication.java`
- `bootstrap/AdminSeedRunner.java` (credential-hardened admin seeding)
- `bootstrap/ShippingFeeStartupWarningRunner.java`
- `config/AppProperties.java` (includes `AdminProperties`, `CorsProperties`)
- `config/SecurityConfig.java` (JWT filter, stateless auth, CORS, permitted endpoints)
- `config/JwtProperties.java`, `config/JwtSecretValidator.java`, `config/DatabasePasswordValidator.java`
- `health/HealthController.java`

### Catalogue (Phase 2 — complete)
- Controllers: `AdminCategoryController`, `CategoryController`, `ProductController`
- Domain: `Category`, `Product`, `StockStatus`
- DTOs: `AdminProductRequest`, `AdminProductResponse`, `CategoryRequest`, `CategoryResponse`, `ProductResponse`, `UpdateProductPriceRequest`, `UpdateProductStockRequest`
- Repositories: `CategoryRepository`, `ProductRepository`, `ProductSpecifications`
- Services: `CategoryService`, `ProductService`

### Authentication and users (Phase 3 — implemented, pending final verification)
- Controllers: `AuthController`, `UserController`
- Domain: `Role`, `User`
- DTOs: `RegisterRequest`, `LoginRequest`, `AuthResponse`, `UserProfileResponse`, `UpdateProfileRequest`
- Repositories: `UserRepository`
- Security: `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, `UserPrincipal`, `LoginRateLimiter` (bounded, atomic)
- Services: `AuthService`, `UserService`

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

### Tests (140 total, 7 skipped without Docker)
- Unit/MVC: `AdminSeedRunnerTest`, `DatabasePasswordValidatorTest`, `JwtSecretValidatorTest`, `ShippingFeeStartupWarningRunnerTest`, `GlobalExceptionHandlerTest`, `HealthControllerTest`, plus catalogue, auth, and user controller/service tests
- Integration (Testcontainers PostgreSQL, skipped without Docker): `AuthIntegrationTest` (4 tests), `SchemaMigrationIntegrationTest` (2 tests), `DevSeedIntegrationTest` (1 test)

**Not yet implemented:** cart (Phase 4), orders (Phase 5), payments (Phase 6), admin order/reporting (Phase 7), frontend (Phase 8).

This inventory is based on inspected source code and test output. Authentication, rate limiting, and credential validation are implemented and unit-tested; Testcontainers integration tests require Docker and CI execution for final verification.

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
