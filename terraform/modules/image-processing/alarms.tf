# Alarm: mensajes atascados en la DLQ. Maximum (no Average) para que un mensaje que
# aparece y se consume dentro del periodo igual cuente.
resource "aws_cloudwatch_metric_alarm" "dlq_messages_high" {
  alarm_name          = "${var.project_name}-${var.environment}-image-dlq-messages-high"
  comparison_operator = "GreaterThanOrEqualToThreshold"
  evaluation_periods  = "1"
  metric_name         = "ApproximateNumberOfMessagesVisible"
  namespace           = "AWS/SQS"
  period              = "300" # 5 minutos
  statistic           = "Maximum"
  threshold           = var.alarm_dlq_threshold
  alarm_description   = "Hay al menos ${var.alarm_dlq_threshold} mensaje(s) en la DLQ: una imagen no se procesó tras 3 intentos"
  alarm_actions       = local.alarm_actions
  treat_missing_data  = "notBreaching"

  dimensions = {
    QueueName = aws_sqs_queue.image_processing_dlq.name
  }

  tags = local.common_tags
}

# Alarm: la Lambda se acerca al timeout. p95 (no Maximum) para ignorar picos aislados.
resource "aws_cloudwatch_metric_alarm" "lambda_duration_high" {
  alarm_name          = "${var.project_name}-${var.environment}-image-processor-duration-high"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = "2"
  metric_name         = "Duration"
  namespace           = "AWS/Lambda"
  period              = "300" # 5 minutos
  extended_statistic  = "p95"
  threshold           = var.alarm_duration_threshold_ms
  alarm_description   = "El p95 de duración de la Lambda supera ${var.alarm_duration_threshold_ms} ms: el timeout de 60 s está cerca"
  alarm_actions       = local.alarm_actions
  treat_missing_data  = "notBreaching"

  dimensions = {
    FunctionName = aws_lambda_function.image_processor.function_name
  }

  tags = local.common_tags
}

# Alarm: mensajes esperando en la cola principal. 3 periodos (15 min) para no avisar
# de una subida normal, que se vacía en segundos con batch_size = 1.
resource "aws_cloudwatch_metric_alarm" "queue_backlog" {
  alarm_name          = "${var.project_name}-${var.environment}-image-queue-backlog"
  comparison_operator = "GreaterThanOrEqualToThreshold"
  evaluation_periods  = "3"
  metric_name         = "ApproximateNumberOfMessagesVisible"
  namespace           = "AWS/SQS"
  period              = "300" # 5 minutos
  statistic           = "Maximum"
  threshold           = var.alarm_backlog_threshold
  alarm_description   = "Hay mensajes en la cola de imágenes durante 15 min: trigger deshabilitado, throttling o consumidor caído"
  alarm_actions       = local.alarm_actions
  treat_missing_data  = "notBreaching"

  dimensions = {
    QueueName = aws_sqs_queue.image_processing_queue.name
  }

  tags = local.common_tags
}

# Alarm: errores de la Lambda (invocaciones fallidas, incluidos timeouts).
resource "aws_cloudwatch_metric_alarm" "lambda_errors_high" {
  alarm_name          = "${var.project_name}-${var.environment}-image-processor-errors-high"
  comparison_operator = "GreaterThanOrEqualToThreshold"
  evaluation_periods  = "1"
  metric_name         = "Errors"
  namespace           = "AWS/Lambda"
  period              = "300" # 5 minutos
  statistic           = "Sum"
  threshold           = var.alarm_errors_threshold
  alarm_description   = "La Lambda acumuló al menos ${var.alarm_errors_threshold} error(es) en 5 minutos"
  alarm_actions       = local.alarm_actions
  treat_missing_data  = "notBreaching"

  dimensions = {
    FunctionName = aws_lambda_function.image_processor.function_name
  }

  tags = local.common_tags
}
