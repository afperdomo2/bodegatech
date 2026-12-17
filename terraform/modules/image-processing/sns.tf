# Topic SNS de alarmas. Uno por entorno; solo se crea si hay destinatarios.
resource "aws_sns_topic" "alarms" {
  count = length(var.alarm_emails) > 0 ? 1 : 0

  name = "${var.project_name}-${var.environment}-alarms"
  tags = local.common_tags
}

# Una suscripción por email. Todas quedan en PendingConfirmation hasta que cada
# destinatario pulsa el enlace del correo que envía AWS. Terraform no puede confirmarlas.
resource "aws_sns_topic_subscription" "alarms_email" {
  for_each = toset(var.alarm_emails)

  topic_arn = aws_sns_topic.alarms[0].arn
  protocol  = "email"
  endpoint  = each.value
}
