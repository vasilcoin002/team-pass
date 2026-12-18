# TeamPass

[![CI](https://github.com/vasilcoin002/team-pass/actions/workflows/ci.yml/badge.svg)](https://github.com/vasilcoin002/team-pass/actions/workflows/ci.yml)

**Corporate SaaS Subscription & Department Budget Tracker** built with Java 25 and Spring Boot 4.

TeamPass provides centralized governance of paid SaaS tools, per-seat license capacities, approval workflows, and monthly department budgets in `CZK`.

---

## Key Features

- **Role-Based Access & Stateless JWT Auth:**
  - `EMPLOYEE` — request licenses, cancel own `PENDING` requests, release own `ACTIVE` licenses.
  - `DEPARTMENT_MANAGER` — acquire licenses directly for themselves, approve/reject requests and revoke licenses strictly within their own department.
  - `ADMIN` — manage SaaS catalog & seat limits, transfer employees between departments, offboard departing employees, and trigger cost revaluation.
- **Monthly Department Budgets (`CZK`):**
  - Automatic monthly budget initialization from department defaults, carrying over active license commitments.
  - Multi-currency product pricing (`CZK`, `EUR`, `USD`) with locked `CZK` cost upon license assignment and current-month revaluation support.
- **Transactional Lifecycle Orchestration:**
  - Atomic employee department transfers (`UserLifecycleService`) with strict fail-fast rollback if the target department lacks sufficient budget.
  - Clean employee offboarding and product deactivation preserving full audit history.
- **Dynamic Multi-Criteria Filtering:**
  - JPA Criteria API filtering (`AbstractCriteriaRepository`) for `Product`, `License`, and `LicenseRequest` with range validation.
- **Unified API Validation & Error Handling:**
  - Jakarta Bean Validation (`@Valid`) and `GlobalExceptionHandler` (`@RestControllerAdvice`) returning consistent `ApiErrorResponse` payloads (`400`, `401`, `403`, `409`).
- **Interactive API Docs:**
  - OpenAPI 3 / Swagger UI with JWT Bearer authentication support.

---

## Tech Stack

- **Language & Framework:** Java 25, Spring Boot 4.1.2
- **Frontend:** React 19, TypeScript, Vite, React Router
- **Persistence:** Spring Data JPA, Hibernate ORM, H2 (runtime & tests)
- **Security:** Spring Security, OAuth2 Resource Server (JWT), JJWT (`0.13.0`)
- **Validation & Docs:** Spring Boot Validation (Jakarta Bean Validation), `springdoc-openapi-starter-webmvc-ui` (`3.3.0`)
- **Build & CI:** Maven / Maven Wrapper, Lombok, JUnit 5, MockMvc, GitHub Actions

---

## Domain Model & Architecture

- **Software Requirements Specification:** [`docs/SRS.md`](docs/SRS.md)
- **Package Structure (`com.example.teampass`):**
  - `model/` — JPA entities (`BaseEntity` `@MappedSuperclass`, `User`, `Department`, `DepartmentMonthlyBudget`, `Product`, `Category`, `License`, `LicenseRequest`, `Price`, `Email`).
  - `repository/` — Spring Data JPA repositories + `AbstractCriteriaRepository` template for Criteria API filtering (`Product`, `License`, `LicenseRequest`).
  - `service/` — domain services + separate orchestration `*LifecycleService` classes (`ProductLifecycleService`, `UserLifecycleService`) to keep cross-domain workflows transactional and free of circular dependencies.
  - `security/` — stateless JWT authentication (`SecurityConfig`, `JwtService`, `AuthService`, `AuthController`).
  - `exception/` & `dto/` — Jakarta Validation request DTOs and `GlobalExceptionHandler` (`@RestControllerAdvice`).
  - `config/` — `OpenApiConfig` (Swagger UI + Bearer auth) and `DemoDataSeeder` (`dev`/`demo` profiles).
- **Frontend (`frontend/`):** React + TypeScript + Vite Web GUI with JWT authentication, role-aware navigation, and `/api` dev proxy.
- **Domain Model Diagram:**

![TeamPass Domain Model](docs/domain_model.png)

---

## Getting Started

### Prerequisites
- **Java 25** (Maven Wrapper `./mvnw` is included)
- **Node.js 22+** & **npm** (for the Web GUI in `frontend/`)

### 1. Configure Environment
Create a `.env` file from [`.env.example`](.env.example) and set a Base64-encoded 256-bit JWT secret:

```bash
cp .env.example .env
# Generate a secret:
openssl rand -base64 32
```

### 2. Run Locally (with Demo Data)
Start the application with the `dev` (or `demo`) profile so `DemoDataSeeder` populates sample departments, users, categories, products, and licenses:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

### 3. Run Frontend (Web GUI)
In a separate terminal:

```bash
npm --prefix frontend install
npm --prefix frontend run dev
```

Open **http://localhost:5173** (the Vite dev server proxies `/api` requests to `http://localhost:8080`).

### 4. Open Swagger UI
Once running, open:
- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs

### Run Everything with Docker (PostgreSQL + Backend + Frontend)
Make sure `.env` is configured (Step 1 above), then run:

```bash
docker compose up --build
```
- **Web GUI:** http://localhost:3000
- **Swagger UI:** http://localhost:8080/swagger-ui.html

### Demo Accounts (`dev` / `demo` profile)
All demo accounts use password: `password123`

| Email | Role | Department |
| :--- | :--- | :--- |
| `admin@teampass.dev` | `ADMIN` | Engineering |
| `manager@teampass.dev` | `DEPARTMENT_MANAGER` | Engineering |
| `employee@teampass.dev` | `EMPLOYEE` | Engineering |
| `designer@teampass.dev` | `EMPLOYEE` | Design |

---

## Running Tests

```bash
./mvnw test
```
