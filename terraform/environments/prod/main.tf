module "image_processing" {
  source = "../../modules/image-processing"

  org_name           = var.org_name
  project_name       = var.project_name
  environment        = "prod"
  backend_api_url    = var.backend_api_url
  internal_api_key   = var.internal_api_key
  allowed_origins    = var.allowed_origins
  force_destroy      = false
  webp_quality       = var.webp_quality
  sns_topic_arn      = var.sns_topic_arn
  log_retention_days = var.log_retention_days
}
