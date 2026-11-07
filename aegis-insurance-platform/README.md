# Aegis Insurance Policy & Claims Adjudication Platform

A development/demo multi-module Java 21 and Spring Boot microservices application. It demonstrates registration/login, policy management, claim eligibility validation, claim tracking and reviewer decisions. It is **not** a production insurance adjudication system and has not been legally or security certified.

## Architecture

```mermaid
flowchart TD
  UI[Vanilla HTML/CSS/JS :5500] --> GW[API Gateway :8080]
  GW --> AUTH[Auth Service :8081]
  GW --> POL[Policy Service :8082]
  GW --> CLAIM[Claim Service :8083]
  GW --> APP[Approval Service :8084]
  CLAIM -->|Eureka service discovery| POL
  APP -->|Eureka service discovery| CLAIM
  AUTH --> DB[(MySQL 8 :3306)]
  POL --> DB
  CLAIM --> DB
  APP --> DB
  GW -. discovery .-> EU[Eureka :8761]
  AUTH -. register .-> EU
  POL -. register .-> EU
  CLAIM -. register .-> EU
  APP -. register .-> EU
```

## Stack
- Java 21, Spring Boot 3.3.5, Spring Cloud 2023.0.3, Maven
- Spring Web, Spring Data JPA, MySQL 8, Bean Validation, Spring Security
- Eureka, Spring Cloud Gateway, Spring Cloud LoadBalancer
- JJWT for token generation/validation in Auth Service
- springdoc OpenAPI, Actuator, JUnit/Spring Boot Test dependencies
- Responsive vanilla JavaScript frontend

## Start (recommended: Docker)
Prerequisite: Docker Desktop running.

```bash
docker compose up --build
```

Open:
- Frontend: http://localhost:5500
- Gateway: http://localhost:8080
- Eureka: http://localhost:8761
- MySQL: localhost:3306 (`root` / `root`, local development only)

Stop with `Ctrl+C`, or run `docker compose down`. Data persists in the `mysql-data` volume; `docker compose down -v` removes that data.

## Start on Windows without Docker
Prerequisites: JDK 21, Maven 3.9+, Node.js 20+, and a local MySQL 8 server with root/root. Run `database/init.sql` or ensure the database user can create `aegis_insurance`. Then run `start-windows.bat`. The launcher opens a terminal per service. `stop-windows.bat` explains safe shutdown; close the dedicated Aegis terminal windows. The included `mvnw` scripts are lightweight Maven availability helpers, not the upstream Maven Wrapper JAR bootstrapper; Docker is the reproducible no-Maven route.

## Modules and ports
| Module | Port | Purpose |
|---|---:|---|
| eureka-server | 8761 | Service registry |
| api-gateway | 8080 | Single frontend API entry |
| auth-service | 8081 | Registration, login, profile |
| policy-service | 8082 | Policy CRUD, eligibility validation |
| claim-service | 8083 | Claim submission, listing, history |
| approval-service | 8084 | Pending review, decision history |
| frontend | 5500 | Browser UI |

All services use the shared development database `aegis_insurance` to keep local setup simple. Tables are service-owned; there are no cross-service JPA relationships. `ddl-auto=update` creates tables on startup. A production deployment should use separate database credentials and migrations.

## API routes
All frontend calls go through `http://localhost:8080/api`.

- `POST /api/auth/register` — `{ "fullName":"Demo User", "email":"demo@example.com", "password":"DemoPass123!", "role":"POLICYHOLDER" }`
- `POST /api/auth/login` — `{ "email":"demo@example.com", "password":"DemoPass123!" }`
- `GET /api/auth/me` — bearer token
- `POST /api/policies` — policy number, policyholderId, policyType, coverageAmount, premiumAmount, startDate, endDate
- `GET /api/policies?page=0&size=20`
- `GET /api/policies/{id}`, `GET /api/policies/number/{policyNumber}`, `PUT /api/policies/{id}`, `PATCH /api/policies/{id}/cancel`
- `GET /api/policies/{id}/validate?incidentDate=2026-10-01&amount=500.00`
- `POST /api/claims` — policyId, policyholderId, claimType, incidentDate, claimAmount, incidentDescription
- `GET /api/claims`, `GET /api/claims/my-claims?policyholderId=1`, `GET /api/claims/{id}`, `GET /api/claims/{id}/history`
- `GET /api/approvals/pending`
- `POST /api/approvals/claim/{claimId}/decision` — `{ "decision":"APPROVED", "reason":"Within coverage", "reviewer":"adjuster@example.com" }`
- `GET /api/approvals/claim/{claimId}/history`

Swagger UI (direct service URLs): `http://localhost:8081/swagger-ui.html`, `http://localhost:8082/swagger-ui.html`, `http://localhost:8083/swagger-ui.html`, `http://localhost:8084/swagger-ui.html`.

## Demo flow
1. Register a policyholder in the frontend, then sign in.
2. Create a policy with Postman or `POST /api/policies`, using dates that include the incident date.
3. Copy the returned policy ID into the claim form and submit a claim amount within the coverage limit.
4. Register a second user with role `ADJUSTER`, sign in, open Approvals and submit a decision.
5. Review claim status and history through the API.

For testing, use separate browser sessions when switching users. Roles in this educational build are selected during registration for convenient demos; this is intentionally unsafe for real deployments and must be replaced with administrator-controlled provisioning.

## JWT and security limitations
- Auth uses BCrypt and signs one-hour HS256 JWTs with `JWT_SECRET` (development default in Compose). Override it in any non-demo environment.
- The current gateway routes and service endpoints are not yet protected by a shared JWT authorization filter. Auth `/me` validates its token, but the other service APIs currently permit access for demo usability. **Do not expose this setup to the public internet or use real personal/insurance data.**
- The browser holds the access token in memory only (not local storage); refreshing the page clears the session. Passwords are not stored in browser storage.
- Logout clears the browser-side token. Server-side token revocation is not implemented.
- Claim submission calls Policy Service before saving. If the policy service is unavailable, the request returns a service-unavailable error. Approval saves its decision only after the Claim Service status update succeeds. This is a synchronous demo flow, not a distributed transaction.
- Approval decision rules are transparent and reviewer-driven; no claim of legal compliance or production readiness is made.

## Testing and build
Run from the repository root:

```bash
mvn clean test
```

or build each service using `mvn -f <module>/pom.xml test`. Docker builds compile the services as part of image creation. Tests have not been executed in this generated environment; verify builds/tests locally before relying on the project. Some runtime behavior depends on Docker, MySQL, network access for Maven dependencies and service startup order.

## Load balancing
Services register with Eureka and use service names for inter-service calls. To test multiple instances, run a second instance on a different `PORT` and use the same DB and Eureka URL, for example `PORT=8085` for a second policy service instance. Load balancing is enabled for the Claim → Policy and Approval → Claim `RestClient` calls and Gateway `lb://` routes. This does not alone guarantee high availability.

## Troubleshooting
- If port 3306 is busy, stop the conflicting MySQL service or change the Compose port mapping.
- If services start before Eureka, they should retry registration; check their logs and the Eureka dashboard.
- If Gateway reports no instances, confirm the service appears in Eureka and inspect the service's `EUREKA_URL`.
- If Maven cannot resolve dependencies, check network/proxy settings and try `mvn -U clean test`.
- Use `docker compose logs -f <service-name>` to inspect a service.
