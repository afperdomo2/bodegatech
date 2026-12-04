# Rol de ejecución de la Lambda
resource "aws_iam_role" "image_lambda_role" {
  name = "${var.project_name}-${var.environment}-lambda-product-image-processor-role"
  tags = local.common_tags

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Action    = "sts:AssumeRole"
      Effect    = "Allow"
      Principal = { Service = "lambda.amazonaws.com" }
    }]
  })
}

# Política de permisos específicos
resource "aws_iam_role_policy" "lambda_permissions" {
  name = "${var.project_name}-${var.environment}-product-image-processor-policy"
  role = aws_iam_role.image_lambda_role.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      # 1. Permisos sobre S3 (Solo lectura/escritura en su carpeta)
      {
        Effect   = "Allow"
        Action   = ["s3:GetObject", "s3:PutObject"]
        Resource = "${aws_s3_bucket.s3_uploads.arn}/products/*"
      },
      # 2. Permisos sobre SQS (Consumir mensajes)
      {
        Effect   = "Allow"
        Action   = ["sqs:ReceiveMessage", "sqs:DeleteMessage", "sqs:GetQueueAttributes"]
        Resource = aws_sqs_queue.image_processing_queue.arn
      },
      # 3. Permisos para Logs (CloudWatch)
      {
        Effect   = "Allow"
        Action   = ["logs:CreateLogGroup", "logs:CreateLogStream", "logs:PutLogEvents"]
        Resource = "arn:aws:logs:*:*:*"
      }
    ]
  })
}
