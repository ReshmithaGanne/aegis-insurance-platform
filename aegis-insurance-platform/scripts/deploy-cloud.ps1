# PowerShell Cloud Deployment Automation Script for Aegis Insurance Platform
param(
    [string]$AwsRegion = "us-east-1",
    [string]$ImageTag = "latest"
)

$ErrorActionPreference = "Stop"
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "  Aegis Insurance Platform - Automated Cloud Deployment   " -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Check prerequisites
Write-Host "[1/4] Verifying CLI tools (Docker, AWS CLI, Terraform)..." -ForegroundColor Yellow
if (-not (Get-Command terraform -ErrorAction SilentlyContinue)) {
    Write-Warning "Terraform not found in PATH. Please install Terraform >= 1.5.0."
}
if (-not (Get-Command aws -ErrorAction SilentlyContinue)) {
    Write-Warning "AWS CLI not found in PATH. Please install AWS CLI."
}
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    Write-Warning "Docker not found in PATH."
}

# 2. Build Docker images locally
Write-Host "[2/4] Building microservice Docker images..." -ForegroundColor Yellow
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot

docker compose build

# 3. Terraform Deployment
Write-Host "[3/4] Initializing and applying Terraform IaC..." -ForegroundColor Yellow
Set-Location (Join-Path $projectRoot "terraform")

if (-not (Test-Path "terraform.tfvars")) {
    Copy-Item "terraform.tfvars.example" "terraform.tfvars"
    Write-Host "Created terraform.tfvars from template." -ForegroundColor Green
}

terraform init
terraform plan -out=tfplan
Write-Host "Review plan above. Applying..." -ForegroundColor Green
terraform apply -auto-approve tfplan

# 4. Deployment Complete
Write-Host "[4/4] Cloud deployment complete!" -ForegroundColor Cyan
terraform output
