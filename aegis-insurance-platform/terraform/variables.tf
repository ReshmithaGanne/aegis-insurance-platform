variable "aws_region" {
  description = "AWS region for deployment"
  type        = string
  default     = "us-east-1"
}

variable "environment" {
  description = "Deployment environment name"
  type        = string
  default     = "production"
}

variable "project_name" {
  description = "Name of the project"
  type        = string
  default     = "aegis-insurance"
}

variable "vpc_cidr" {
  description = "CIDR block for the VPC"
  type        = string
  default     = "10.0.0.0/16"
}

variable "public_subnet_cidrs" {
  description = "CIDR blocks for public subnets"
  type        = list(string)
  default     = ["10.0.1.0/24", "10.0.2.0/24"]
}

variable "private_subnet_cidrs" {
  description = "CIDR blocks for private subnets"
  type        = list(string)
  default     = ["10.0.10.0/24", "10.0.20.0/24"]
}

variable "db_name" {
  description = "MySQL database name"
  type        = string
  default     = "aegis_insurance"
}

variable "db_username" {
  description = "MySQL master username"
  type        = string
  default     = "aegisadmin"
}

variable "db_password" {
  description = "MySQL master password"
  type        = string
  sensitive   = true
  default     = "AegisSecureDBPass2026!"
}

variable "jwt_secret" {
  description = "HMAC-SHA256 secret key for JWT token generation and validation"
  type        = string
  sensitive   = true
  default     = "AegisDevelopmentSecretKey-ChangeMe-2026-AtLeast32Bytes"
}

variable "container_cpu" {
  description = "Fargate container CPU units (256 = 0.25 vCPU, 512 = 0.5 vCPU)"
  type        = number
  default     = 512
}

variable "container_memory" {
  description = "Fargate container memory in MiB"
  type        = number
  default     = 1024
}

variable "ecr_image_tag" {
  description = "Tag of container images to deploy"
  type        = string
  default     = "latest"
}
