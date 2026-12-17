# Cola de mensajes fallidos (Auditoría)
resource "aws_sqs_queue" "image_processing_dlq" {
  name = "${var.org_name}-${var.project_name}-${var.environment}-product-images-processing-dlq"
  tags = local.common_tags
}

# Cola principal de procesamiento
resource "aws_sqs_queue" "image_processing_queue" {
  name                       = "${var.org_name}-${var.project_name}-${var.environment}-product-images-processing-queue"
  message_retention_seconds  = 86400 # 1 día de vida por si algo falla
  receive_wait_time_seconds  = 10    # Long polling para ahorrar costos
  visibility_timeout_seconds = 360   # 6x Lambda timeout (60s), requerido por AWS
  tags                       = local.common_tags

  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.image_processing_dlq.arn
    maxReceiveCount     = 3 # Reintentos antes de ir a la DLQ
  })
}

# Política para permitir que S3 envíe mensajes a esta cola
resource "aws_sqs_queue_policy" "allow_s3_events" {
  queue_url = aws_sqs_queue.image_processing_queue.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "s3.amazonaws.com" }
      Action    = "sqs:SendMessage"
      Resource  = aws_sqs_queue.image_processing_queue.arn
      Condition = {
        ArnLike = { "aws:SourceArn" : aws_s3_bucket.s3_uploads.arn }
      }
    }]
  })
}
