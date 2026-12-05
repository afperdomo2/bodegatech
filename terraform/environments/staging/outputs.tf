output "bucket_name" {
  value       = module.image_processing.bucket_name
  description = "Nombre del bucket S3 de imágenes"
}

output "bucket_arn" {
  value       = module.image_processing.bucket_arn
  description = "ARN del bucket S3 de imágenes"
}

output "lambda_function_arn" {
  value       = module.image_processing.lambda_function_arn
  description = "ARN de la Lambda de procesamiento de imágenes"
}

output "lambda_function_name" {
  value       = module.image_processing.lambda_function_name
  description = "Nombre de la Lambda de procesamiento de imágenes"
}

output "sqs_queue_url" {
  value       = module.image_processing.sqs_queue_url
  description = "URL de la cola SQS de procesamiento"
}

output "sqs_dlq_url" {
  value       = module.image_processing.sqs_dlq_url
  description = "URL de la cola muerta (DLQ)"
}

output "cloudwatch_log_group" {
  value       = module.image_processing.cloudwatch_log_group
  description = "Nombre del log group de CloudWatch de la Lambda"
}

output "alarm_topic_arn" {
  value       = module.image_processing.alarm_topic_arn
  description = "ARN del topic SNS de alarmas (vacío si alarm_emails está vacío)"
}

output "spa_url" {
  value       = module.app_hosting.spa_url
  description = "URL pública de la SPA"
}

output "api_url" {
  value       = module.app_hosting.api_url
  description = "URL pública de la API"
}

output "alb_dns_name" {
  value       = module.app_hosting.alb_dns_name
  description = "DNS name del ALB (destino del CNAME de Cloudflare)"
}

output "ecr_api_repository_url" {
  value       = module.app_hosting.ecr_api_repository_url
  description = "Repositorio ECR del backend"
}

output "ecr_spa_repository_url" {
  value       = module.app_hosting.ecr_spa_repository_url
  description = "Repositorio ECR de la SPA"
}

output "rds_address" {
  value       = module.app_hosting.rds_address
  description = "Host de PostgreSQL"
}

output "admin_password" {
  value       = module.app_hosting.admin_password
  description = "Contraseña del admin inicial (solo si admin_bootstrap_enabled)"
  sensitive   = true
}
