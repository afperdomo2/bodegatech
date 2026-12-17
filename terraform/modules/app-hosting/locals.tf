locals {
  name_prefix = "${var.project_name}-${var.environment}"

  common_tags = {
    organization = var.org_name
    project      = var.project_name
    environment  = var.environment
    owner        = "felipe"
    created_by   = "terraform"
  }

  api_image = "${aws_ecr_repository.api.repository_url}:${var.api_image_tag}"
  spa_image = "${aws_ecr_repository.spa.repository_url}:${var.spa_image_tag}"

  cors_origin   = "https://${var.domain_name}"
  app_url       = "https://${var.domain_name}"
  s3_public_url = "https://${var.images_bucket_name}.s3.${var.region}.amazonaws.com"

  api_environment = [
    { name = "SPRING_PROFILES_ACTIVE", value = var.environment },
    { name = "DB_URL", value = "jdbc:postgresql://${aws_db_instance.this.address}:5432/${var.db_name}" },
    { name = "DB_USER", value = var.db_username },
    { name = "CORS_ALLOWED_ORIGINS", value = local.cors_origin },
    { name = "AWS_REGION", value = var.region },
    { name = "AWS_S3_BUCKET_NAME", value = var.images_bucket_name },
    { name = "AWS_S3_PUBLIC_URL", value = local.s3_public_url },
    { name = "APP_AUTH_REGISTRATION_ENABLED", value = "false" },
    { name = "APP_ADMIN_BOOTSTRAP_ENABLED", value = tostring(var.admin_bootstrap_enabled) },
    { name = "APP_ADMIN_NAME", value = var.admin_name },
    { name = "APP_ADMIN_EMAIL", value = var.admin_email },
    { name = "SESSION_COOKIE_SECURE", value = "true" },
  ]

  api_environment_proxied = var.cloudflare_proxied ? [
    { name = "RATE_LIMIT_CLIENT_IP_HEADER", value = "CF-Connecting-IP" },
  ] : []

  api_secrets = [
    { name = "DB_PASSWORD", valueFrom = aws_secretsmanager_secret.db_password.arn },
    { name = "API_KEY", valueFrom = aws_secretsmanager_secret.api_key.arn },
    { name = "REMEMBER_ME_KEY", valueFrom = aws_secretsmanager_secret.remember_me_key.arn },
    { name = "APP_ADMIN_PASSWORD", valueFrom = aws_secretsmanager_secret.admin_password.arn },
  ]

  spa_environment = [
    { name = "API_URL", value = "${local.app_url}/api" },
    { name = "REGISTRATION_ENABLED", value = "false" },
  ]
}
