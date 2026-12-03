locals {
  common_tags = {
    organization = var.org_name
    project      = var.project_name
    environment  = var.environment
    owner        = "felipe"
    created_by   = "terraform"
  }

  # Topic de alarmas del entorno. `try` cubre el caso count = 0 (sin destinatarios).
  alarm_topic_arn = try(aws_sns_topic.alarms[0].arn, "")

  # Sin topic no hay destinatario: la alarma existe pero no notifica a nadie.
  alarm_actions = local.alarm_topic_arn != "" ? [local.alarm_topic_arn] : []
}
