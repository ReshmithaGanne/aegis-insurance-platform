#!/bin/bash
set -e

echo "=========================================================="
echo "  Aegis Insurance Platform - Automated Cloud Deployment   "
echo "=========================================================="

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "[1/3] Building microservice container images..."
cd "$PROJECT_ROOT"
docker compose build

echo "[2/3] Initializing Terraform..."
cd "$PROJECT_ROOT/terraform"
if [ ! -f "terraform.tfvars" ]; then
    cp terraform.tfvars.example terraform.tfvars
    echo "Created terraform.tfvars from example template."
fi

terraform init
terraform plan -out=tfplan

echo "[3/3] Applying Terraform infrastructure..."
terraform apply -auto-approve tfplan

echo "Cloud deployment complete! Endpoints:"
terraform output
