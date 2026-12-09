<CodeBlock language="markdown" editable>
# Project Instructions: Mortivir Health Enterprise

1. Project Overview
Build and maintain a production-quality e-commerce application for Mortivir Health Enterprise, a Nigerian wellness and massage equipment business.

The application supports customers purchasing products in NGN and administrators managing products, inventory, orders and sales.
2. Technology Stack
- Java 21
- Spring Boot 3
- Maven
- Spring Data JPA
- Spring Security
- PostgreSQL
- Flyway
- JWT authentication
- BCrypt password hashing
- React with Vite
- Paystack payments
- Spring Mail
- JUnit 5, Mockito, MockMvc and Testcontainers
- Docker and GitHub Actions
3. Architecture Rules
- Follow controller -> service -> repository architecture.
- Controllers must not contain business logic.
- Never expose JPA entities directly through API responses.
- Use DTOs for requests and responses.
- Use BigDecimal for monetary values.
- Store timestamps in UTC.
- Use environment variables for secrets.
- All API endpoints must use /api/v1.
- Use Flyway for database schema changes.
- Maintain consistent exception handling.
4. Existing Project Structure
The existing backend uses the package:
com.motivir.store

Existing modules include:
- bootstrap
- catalogue
- common
- config
- health
Existing catalogue functionality includes:
- Product management
- Category management
- Product search and specifications
- Pagination
- Stock and price management
Existing database migrations and integration tests must be preserved.

Do not rename existing packages or classes without approval.
5. Development Rules
- This is an existing project, not a new project.
- Never regenerate the application from scratch.
- Inspect existing code before implementing anything.
- Reuse existing classes and services where appropriate.
- Avoid duplicate functionality.
- Preserve working functionality.
- Do not remove existing tests.
- Do not introduce unnecessary dependencies.
- Do not expose secrets.
- Ask before making architectural decisions that contradict the original specification.
6. Testing Requirements
- Run relevant tests after every implementation.
- Fix failing tests before proceeding.
- Add tests for new business rules.
- Use integration tests for database-dependent functionality.
- Never claim a feature is complete without verification.
7. Development Workflow
The original project specification defines nine phases:
1. Project skeleton
2. Catalogue
3. Authentication
4. Shopping cart
5. Orders
6. Payments
7. Admin functionality
8. Frontend
9. Hardening and documentation
Determine the actual completion status of each phase from the existing code and tests.

Do not assume a phase is complete merely because its files exist.

Complete one phase at a time and request approval before starting the next phase.
8. Important Instruction
Always explain:
- What you are changing.
- Why the change is necessary.
- Which files are affected.
- Which tests were executed.
- Whether the tests passed.
Prefer maintainable, beginner-readable code over unnecessary complexity.
</CodeBlock>