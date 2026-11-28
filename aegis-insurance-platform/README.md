# Aegis Insurance Policy & Claims Adjudication Platform

[![Build Status](https://img.shields.io/badge/Build-Passing-brightgreen.svg)]()
[![Java](https://img.shields.io/badge/Java-21-orange.svg)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen.svg)]()
[![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2023.0.3-blue.svg)]()
[![Terraform](https://img.shields.io/badge/IaC-Terraform%201.5%2B-purple.svg)]()
[![Docker](https://img.shields.io/badge/Docker-Compose-blue.svg)]()
[![GitHub](https://img.shields.io/badge/GitHub-ReshmithaGanne-black.svg)](https://github.com/ReshmithaGanne/aegis-insurance-platform)

**Author / Maintainer:** [ReshmithaGanne](https://github.com/ReshmithaGanne)  
**Repository:** [https://github.com/ReshmithaGanne/aegis-insurance-platform](https://github.com/ReshmithaGanne/aegis-insurance-platform)

A production-ready, modular multi-microservice platform built with **Java 21**, **Spring Boot 3.3.5**, **Spring Cloud 2023**, and **MySQL 8**. The system delivers end-to-end policy lifecycle management, real-time eligibility adjudication, adjuster workflow automation, a **Cryptographic SHA-256 Tamper-Proof Audit Hash-Chain**, role-based access control (RBAC), and automated cloud infrastructure via **Terraform**.

---

## Architecture

```mermaid
flowchart TD
  UI["Vanilla HTML/CSS/JS\nFrontend (:5500)"] --> GW["API Gateway (:8080)\nGlobal JWT Filter"]
  
  subgraph Discovery ["Service Discovery"]
    EU["Netflix Eureka Server (:8761)"]
  end

  subgraph Microservices ["Business Services Cluster"]
    AUTH["Auth Service (:8081)\nJWT Issuance & BCrypt"]
    POL["Policy Service (:8082)\nPolicy CRUD & Date/Limit Validation"]
    CLAIM["Claim Service (:8083)\nState Machine & Tamper-Proof Audit Ledger"]
    APP["Approval Service (:8084)\nAdjuster Adjudication & Audit Log"]
  end

  DB[("MySQL 8 (:3306)\naegis_insurance")]

  GW -->|lb://AUTH-SERVICE| AUTH
  GW -->|lb://POLICY-SERVICE| POL
  GW -->|lb://CLAIM-SERVICE| CLAIM
  GW -->|lb://APPROVAL-SERVICE| APP

  CLAIM -->|Secure RestClient + Service JWT| POL
  APP -->|Secure RestClient + Service JWT| CLAIM

  AUTH --> DB
  POL --> DB
  CLAIM --> DB
  APP --> DB

  GW -. Discovery .-> EU
  AUTH -. Register .-> EU
  POL -. Register .-> EU
  CLAIM -. Register .-> EU
  APP -. Register .-> EU
```

---

## 1. System Modules & Port Mapping

| Service | Port | Description & Responsibilities |
|---|---:|---|
| **`eureka-server`** | 8761 | Centralized Netflix Eureka registry; dynamic peer discovery and heartbeat tracking. |
| **`api-gateway`** | 8080 | Reactive Spring Cloud Gateway; routing, CORS, and `JwtGlobalFilter` enforcing security. |
| **`auth-service`** | 8081 | BCrypt hashing, user registration, JWT generation (HS256, 1hr TTL), `/me` profile. |
| **`policy-service`** | 8082 | Policy creation (Admin/Adjuster), retrieval, and dynamic date/coverage validation. |
| **`claim-service`** | 8083 | Claim intake, eligibility verification, state transitions, and **Cryptographic Audit Ledger**. |
| **`approval-service`** | 8084 | Adjuster approval queue, decision enforcement (`APPROVED`/`REJECTED`/`REQUIRES_INFO`). |
| **`frontend`** | 5500 | Responsive, accessible SPA (Vanilla HTML5/CSS3/JavaScript, Node.js static server). |

---

## 2. Advanced Security Architecture (JWT & RBAC)

1. **API Gateway Global Filter (`JwtGlobalFilter`)**:
   - Whitelists public paths (`/api/auth/register`, `/api/auth/login`, Actuator).
   - Rejects unauthenticated requests to protected endpoints with **HTTP 401 Unauthorized**.
   - Extracts claims (`sub`, `role`) and injects downstream headers (`X-Auth-User`, `X-Auth-Role`).
2. **Stateless Service-Level RBAC (`JwtAuthenticationFilter`)**:
   - Deployed on all downstream services.
   - Enforces granular role authorities:
     - `POST /policies`, `PUT /policies/*`, `PATCH /policies/*/cancel`: **`ADJUSTER`**, **`ADMIN`**
     - `GET /policies`: **`POLICYHOLDER`**, **`ADJUSTER`**, **`ADMIN`**, **`SERVICE`**
     - `POST /claims`: **`POLICYHOLDER`**, **`ADJUSTER`**, **`ADMIN`**
     - `GET /claims` (all): **`ADJUSTER`**, **`ADMIN`**, **`SERVICE`**
     - `GET /claims/my-claims`: Authenticated owner access
     - `PATCH /claims/*/status`: **`ADJUSTER`**, **`ADMIN`**, **`SERVICE`**
     - `GET /approvals/pending`: **`ADJUSTER`**, **`ADMIN`**
3. **Inter-Service Authentication (`ServiceTokenProvider`)**:
   - `claim-service` and `approval-service` issue high-privilege `ROLE_SERVICE` JWT tokens to securely authenticate inter-service REST calls.

---

## 3. 🛡️ Unique Feature: Cryptographic Tamper-Evident Audit Ledger

To prevent internal and external insurance fraud, `claim-service` integrates a **Blockchain-style SHA-256 Hash Chaining Mechanism** inside the database:

* Each state change creates a `ClaimHistory` block linked to the previous entry via:
  $$\text{hash}_n = \text{SHA-256}(\text{claimId} \parallel \text{status} \parallel \text{note} \parallel \text{actor} \parallel \text{timestamp} \parallel \text{hash}_{n-1})$$
* **Verification Endpoint:** `GET /api/claims/{id}/verify-audit` traverses the audit trail and recalculates every hash.
* If any record in the database is modified, injected, or altered out-of-band:
  - Return Status: `TAMPERED`
  - Flags `failedEntryId` and exact index where the hash chain broke.
* **Frontend UI Integration:** Both Policyholders and Adjusters have a **"🛡️ Verify Cryptographic Audit Chain"** button to visually inspect provenance and hash fingerprints.

---

## 4. Cloud Deployment & Terraform Infrastructure as Code (IaC)

Complete production infrastructure is automated via HashiCorp Terraform under [`/terraform`](terraform/):

* **Cloud Provider:** Amazon Web Services (AWS)
* **Compute:** AWS ECS Fargate (Serverless container deployment)
* **Networking:** Multi-AZ VPC (`10.0.0.0/16`) with Public & Private Subnets across 2 Availability Zones
* **Database:** Amazon RDS MySQL 8 (Multi-AZ, private subnet isolation, encrypted storage)
* **Load Balancer:** AWS Application Load Balancer (ALB) with path-based routing (`/api/*` to Gateway, `/*` to Frontend)
* **Monitoring:** AWS CloudWatch centralized log groups per microservice

### Automated Deployment Commands:
```bash
# 1. Navigate to terraform directory
cd terraform

# 2. Initialize modules and providers
terraform init

# 3. Preview infrastructure plan
terraform plan

# 4. Deploy to AWS
terraform apply -auto-approve
```
*Automated scripts are available at [`scripts/deploy-cloud.ps1`](scripts/deploy-cloud.ps1) and [`scripts/deploy-cloud.sh`](scripts/deploy-cloud.sh).*

---

## 5. Automated Testing & Verification

A comprehensive test suite built on **JUnit 5**, **AssertJ**, **Spring Boot Test**, and **MockMvc** with an isolated **H2 in-memory test profile**:

```powershell
# Run the entire test suite across all 6 microservices
mvn test "-Dspring.profiles.active=test"
```

### Verified Test Matrix:
* **`eureka-server`**: Context initialization and discovery registration.
* **`api-gateway`**: Route security, public endpoint passthrough, 401 unauthorized rejection, header propagation.
* **`auth-service`**: Registration (positive/negative), login, JWT signing, token expiry, tampered signature detection.
* **`policy-service`**: Date logic, coverage limits, role-based 403 authorization.
* **`claim-service`**: Submission, validation, state transition, hash-chain generation, and direct database tamper detection.
* **`approval-service`**: Pending queue, decision execution, duplicate prevention.

---

## 6. Local Quick Start

### Option A: Docker (Recommended)
```bash
docker compose up --build
```
* **Frontend Portal:** [http://localhost:5500](http://localhost:5500)
* **API Gateway:** [http://localhost:8080](http://localhost:8080)
* **Eureka Registry:** [http://localhost:8761](http://localhost:8761)

### Option B: Windows Native Script
```cmd
.\start-windows.bat
```

---

## 7. Individual Viva Defense & Reviewer Q&A

**Q1: What makes your microservices architecture robust and resilient?**  
> *"All microservices are independently deployable and decoupled. We utilize Netflix Eureka for client-side discovery and Spring Cloud LoadBalancer. Downstream inter-service calls use `@LoadBalanced RestClient` with dedicated error handling and fallback statuses (503 Service Unavailable, 422 Unprocessable Entity)."*

**Q2: How is security handled across the distributed system?**  
> *"We implemented a defense-in-depth model: First, the API Gateway runs a reactive `JwtGlobalFilter` that validates incoming Bearer tokens before routing. Second, every microservice runs its own `JwtAuthenticationFilter` establishing a stateless Spring Security context with fine-grained RBAC (`ROLE_POLICYHOLDER`, `ROLE_ADJUSTER`, `ROLE_ADMIN`, `ROLE_SERVICE`). Third, inter-service communication uses signed `ROLE_SERVICE` JWT tokens."*

**Q3: What unique database or domain-specific feature did you introduce?**  
> *"We designed and implemented a Cryptographic Audit Ledger for insurance claims. Every adjudication event generates a SHA-256 hash linked to the previous record's hash. The `/verify-audit` endpoint validates the mathematical integrity of the history, ensuring that even privileged database administrators cannot modify claim decisions undetected."*

**Q4: How is Cloud Deployment handled?**  
> *"We wrote complete Infrastructure as Code (IaC) using Terraform for AWS. It provisions a custom VPC with public and private subnets, an Amazon RDS MySQL instance, an Application Load Balancer with path-based routing, and ECS Fargate serverless containers with CloudWatch logging."*

---

**GitHub Repository:** [https://github.com/ReshmithaGanne/aegis-insurance-platform](https://github.com/ReshmithaGanne/aegis-insurance-platform)
