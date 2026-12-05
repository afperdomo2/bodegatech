resource "random_password" "db" {
  length  = 32
  special = false
}

resource "random_password" "remember_me" {
  length  = 48
  special = false
}

resource "random_password" "admin" {
  length  = 24
  special = false
}

resource "aws_secretsmanager_secret" "db_password" {
  name                    = "${local.name_prefix}-db-password"
  description             = "Contraseña de PostgreSQL de ${local.name_prefix}"
  recovery_window_in_days = 0

  tags = local.common_tags
}

resource "aws_secretsmanager_secret_version" "db_password" {
  secret_id     = aws_secretsmanager_secret.db_password.id
  secret_string = random_password.db.result
}

resource "aws_secretsmanager_secret" "api_key" {
  name                    = "${local.name_prefix}-api-key"
  description             = "API key interna (Lambda -> backend) de ${local.name_prefix}"
  recovery_window_in_days = 0

  tags = local.common_tags
}

resource "aws_secretsmanager_secret_version" "api_key" {
  secret_id     = aws_secretsmanager_secret.api_key.id
  secret_string = var.internal_api_key
}

resource "aws_secretsmanager_secret" "remember_me_key" {
  name                    = "${local.name_prefix}-remember-me-key"
  description             = "Clave de firma de remember-me de ${local.name_prefix}"
  recovery_window_in_days = 0

  tags = local.common_tags
}

resource "aws_secretsmanager_secret_version" "remember_me_key" {
  secret_id     = aws_secretsmanager_secret.remember_me_key.id
  secret_string = random_password.remember_me.result
}

resource "aws_secretsmanager_secret" "admin_password" {
  name                    = "${local.name_prefix}-admin-password"
  description             = "Contraseña del admin inicial de ${local.name_prefix}"
  recovery_window_in_days = 0

  tags = local.common_tags
}

resource "aws_secretsmanager_secret_version" "admin_password" {
  secret_id     = aws_secretsmanager_secret.admin_password.id
  secret_string = random_password.admin.result
}
