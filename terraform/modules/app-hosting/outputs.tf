output "alb_dns_name" {
  value       = aws_lb.this.dns_name
  description = "DNS name del ALB (destino del CNAME de Cloudflare)"
}

output "alb_zone_id" {
  value       = aws_lb.this.zone_id
  description = "Hosted zone ID del ALB"
}

output "api_url" {
  value       = "${local.app_url}/api"
  description = "URL pública de la API"
}

output "spa_url" {
  value       = local.app_url
  description = "URL pública de la SPA"
}

output "ecr_api_repository_url" {
  value       = aws_ecr_repository.api.repository_url
  description = "Repositorio ECR del backend"
}

output "ecr_spa_repository_url" {
  value       = aws_ecr_repository.spa.repository_url
  description = "Repositorio ECR de la SPA"
}

output "rds_address" {
  value       = aws_db_instance.this.address
  description = "Host de PostgreSQL"
}

output "rds_port" {
  value       = aws_db_instance.this.port
  description = "Puerto de PostgreSQL"
}

output "db_password_secret_arn" {
  value       = aws_secretsmanager_secret.db_password.arn
  description = "ARN del secreto de la contraseña de PostgreSQL"
}

output "admin_password" {
  value       = random_password.admin.result
  description = "Contraseña del admin inicial (solo si admin_bootstrap_enabled)"
  sensitive   = true
}

output "api_log_group" {
  value       = aws_cloudwatch_log_group.api.name
  description = "Log group de la API"
}

output "spa_log_group" {
  value       = aws_cloudwatch_log_group.spa.name
  description = "Log group de la SPA"
}
