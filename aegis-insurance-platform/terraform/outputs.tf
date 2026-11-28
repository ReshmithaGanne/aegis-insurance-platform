output "deployment_url" {
  description = "The primary accessible deployment URL (Application Load Balancer DNS)"
  value       = "http://${aws_lb.main.dns_name}"
}

output "api_gateway_url" {
  description = "The direct API Gateway entry URL"
  value       = "http://${aws_lb.main.dns_name}/api"
}

output "frontend_url" {
  description = "Frontend Web UI URL"
  value       = "http://${aws_lb.main.dns_name}"
}

output "eureka_dashboard_url" {
  description = "Eureka Service Discovery Dashboard URL"
  value       = "http://${aws_lb.main.dns_name}:8761"
}

output "rds_endpoint" {
  description = "The RDS MySQL connection endpoint"
  value       = aws_db_instance.mysql.endpoint
}

output "ecs_cluster_name" {
  description = "The ECS Cluster name"
  value       = aws_ecs_cluster.main.name
}

output "vpc_id" {
  description = "The ID of the provisioned VPC"
  value       = aws_vpc.main.id
}
