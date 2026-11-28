# Aegis Insurance Platform — Cloud Deployment & Terraform IaC

This directory contains the production-grade **Infrastructure as Code (IaC)** configuration using HashiCorp Terraform to deploy the entire Aegis Insurance microservices platform to **Amazon Web Services (AWS)** using **Amazon ECS Fargate**, **Application Load Balancers (ALB)**, and **AWS RDS MySQL 8**.

---

## 1. Architecture Provisioned by Terraform

```
               [ Internet Users ]
                       │
                       ▼
        [ AWS Application Load Balancer (ALB) ]
         ├── http://<alb-dns>/       ──► [ Frontend :5500 ] (ECS Fargate)
         ├── http://<alb-dns>/api/*  ──► [ API Gateway :8080 ] (ECS Fargate)
         └── http://<alb-dns>:8761   ──► [ Eureka Server :8761 ] (ECS Fargate)
                       │
     ┌─────────────────┴─────────────────┐
     │ (Private Subnets - Inter-Service) │
     ▼                                   ▼
 [ Auth Service :8081 ]         [ Policy Service :8082 ]
 [ Claim Service :8083 ]        [ Approval Service :8084 ]
     │                                   │
     └─────────────────┬─────────────────┘
                       ▼
             [ AWS RDS MySQL 8 ]
         (Multi-AZ, Encrypted, 3306)
```

---

## 2. Infrastructure Components

1. **Virtual Private Cloud (VPC):** Multi-AZ VPC (`10.0.0.0/16`) with 2 Public Subnets and 2 Private Subnets.
2. **Security Groups:**
   - `alb-sg`: Permits external HTTP traffic on port 80 and port 8761.
   - `ecs-tasks-sg`: Permits traffic from ALB and internal inter-service container traffic.
   - `rds-sg`: Restricts MySQL port 3306 exclusively to ECS tasks.
3. **AWS RDS (MySQL 8.0):** Managed transactional database running in private subnets with auto-scaling storage.
4. **AWS ECS (Elastic Container Service):** Serverless Fargate cluster running containerized microservices.
5. **AWS CloudWatch:** Dedicated log groups per microservice for centralized logging and container monitoring.
6. **Application Load Balancer:** Path-based routing (`/api/*` to Gateway, `/*` to Frontend) with health checks.

---

## 3. How to Deploy

### Prerequisites
* [Terraform CLI (>= 1.5.0)](https://developer.hashicorp.com/terraform/downloads)
* [AWS CLI](https://aws.amazon.com/cli/) configured with valid AWS credentials (`aws configure`)
* [Docker Desktop](https://www.docker.com/) for building container images

### Step 1: Prepare Variables
Copy the example variables file:
```bash
cp terraform.tfvars.example terraform.tfvars
```
Update `terraform.tfvars` with your secure database password and JWT secret.

### Step 2: Initialize Terraform
```bash
terraform init
```

### Step 3: Plan Infrastructure
```bash
terraform plan
```

### Step 4: Apply & Deploy
```bash
terraform apply -auto-approve
```

### Step 5: View Deployment Outputs
Once applied, Terraform outputs the live public endpoints:
```bash
Outputs:
deployment_url        = "http://aegis-insurance-alb-123456789.us-east-1.elb.amazonaws.com"
api_gateway_url       = "http://aegis-insurance-alb-123456789.us-east-1.elb.amazonaws.com/api"
eureka_dashboard_url  = "http://aegis-insurance-alb-123456789.us-east-1.elb.amazonaws.com:8761"
rds_endpoint          = "aegis-insurance-mysql.c3xxxx.us-east-1.rds.amazonaws.com:3306"
```

---

## 4. Teardown
To destroy all provisioned cloud resources and stop billing:
```bash
terraform destroy -auto-approve
```
