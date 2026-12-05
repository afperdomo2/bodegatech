locals {
  app_url = "https://${var.domain_name}"
}

module "image_processing" {
  source = "../../modules/image-processing"

  org_name           = var.org_name
  project_name       = var.project_name
  environment        = "staging"
  backend_api_url    = local.app_url
  internal_api_key   = var.internal_api_key
  allowed_origins    = [local.app_url]
  force_destroy      = false
  webp_quality       = var.webp_quality
  alarm_emails       = var.alarm_emails
  log_retention_days = var.log_retention_days
}

module "network" {
  source = "../../modules/network"

  org_name     = var.org_name
  project_name = var.project_name
  environment  = "staging"
  vpc_cidr     = var.vpc_cidr
}

resource "aws_acm_certificate" "app" {
  domain_name       = var.domain_name
  validation_method = "DNS"

  lifecycle {
    create_before_destroy = true
  }

  tags = {
    organization = var.org_name
    project      = var.project_name
    environment  = "staging"
    owner        = "felipe"
    created_by   = "terraform"
  }
}

resource "cloudflare_dns_record" "validation" {
  for_each = {
    for dvo in aws_acm_certificate.app.domain_validation_options : dvo.domain_name => dvo
  }

  zone_id = var.cloudflare_zone_id
  name    = trimsuffix(each.value.resource_record_name, ".")
  type    = each.value.resource_record_type
  content = trimsuffix(each.value.resource_record_value, ".")
  ttl     = 60
  proxied = false
  comment = "Validación ACM de ${var.domain_name}"
}

resource "aws_acm_certificate_validation" "app" {
  certificate_arn = aws_acm_certificate.app.arn

  validation_record_fqdns = [
    for record in cloudflare_dns_record.validation : trimsuffix(record.name, ".")
  ]

  timeouts {
    create = "15m"
  }
}

module "app_hosting" {
  source = "../../modules/app-hosting"

  org_name     = var.org_name
  project_name = var.project_name
  environment  = "staging"
  region       = var.region

  vpc_id                = module.network.vpc_id
  public_subnet_ids     = module.network.public_subnet_ids
  private_subnet_ids    = module.network.private_subnet_ids
  alb_security_group_id = module.network.alb_security_group_id
  ecs_security_group_id = module.network.ecs_security_group_id
  rds_security_group_id = module.network.rds_security_group_id

  images_bucket_name = module.image_processing.bucket_name
  images_bucket_arn  = module.image_processing.bucket_arn

  domain_name     = var.domain_name
  certificate_arn = aws_acm_certificate_validation.app.certificate_arn

  api_image_tag = var.api_image_tag
  spa_image_tag = var.spa_image_tag
  desired_count = var.desired_count

  db_instance_class = var.db_instance_class

  internal_api_key        = var.internal_api_key
  admin_bootstrap_enabled = var.admin_bootstrap_enabled
  admin_name              = var.admin_name
  admin_email             = var.admin_email
  cloudflare_proxied      = var.cloudflare_proxied
  log_retention_days      = var.log_retention_days
}

resource "cloudflare_dns_record" "app" {
  zone_id = var.cloudflare_zone_id
  name    = var.domain_name
  type    = "CNAME"
  content = module.app_hosting.alb_dns_name
  proxied = var.cloudflare_proxied
  ttl     = var.cloudflare_proxied ? 1 : 300
  comment = "BodegaTech staging"
}
