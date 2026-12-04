# Log Group para Lambda
resource "aws_cloudwatch_log_group" "lambda_logs" {
  name              = "/aws/lambda/${aws_lambda_function.image_processor.function_name}"
  retention_in_days = var.log_retention_days
  tags              = local.common_tags
}

# Metric Filter: Imágenes procesadas exitosamente
resource "aws_cloudwatch_log_metric_filter" "image_processing_success" {
  name           = "${var.project_name}-${var.environment}-image-processing-success"
  log_group_name = aws_cloudwatch_log_group.lambda_logs.name
  pattern        = "IMAGE_PROCESSED"

  metric_transformation {
    name      = "ImageProcessingSuccess"
    namespace = "BodegaTech/ImageProcessing"
    value     = "1"
  }
}

# Metric Filter: Errores de procesamiento
resource "aws_cloudwatch_log_metric_filter" "image_processing_error" {
  name           = "${var.project_name}-${var.environment}-image-processing-error"
  log_group_name = aws_cloudwatch_log_group.lambda_logs.name
  pattern        = "ERROR"

  metric_transformation {
    name      = "ImageProcessingError"
    namespace = "BodegaTech/ImageProcessing"
    value     = "1"
  }
}
