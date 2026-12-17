# Instalar dependencias de Node.js antes de empaquetar
resource "null_resource" "install_lambda_deps" {
  triggers = {
    package_json = filemd5("${path.module}/lambda/package.json")
    package_lock = filemd5("${path.module}/lambda/package-lock.json")
  }

  provisioner "local-exec" {
    command     = "npm install --os=linux --cpu=arm64 --libc=glibc --omit=dev"
    working_dir = "${path.module}/lambda"
  }
}

# Empaquetado automático del código
data "archive_file" "lambda_zip" {
  type        = "zip"
  source_dir  = "${path.module}/lambda"
  output_path = "${path.module}/lambda_function_payload.zip"
  depends_on  = [null_resource.install_lambda_deps]
}

resource "aws_lambda_function" "image_processor" {
  filename      = data.archive_file.lambda_zip.output_path
  function_name = "${var.project_name}-${var.environment}-product-image-processor"
  role          = aws_iam_role.image_lambda_role.arn
  handler       = "index.handler"
  runtime       = "nodejs22.x"
  architectures = ["arm64"] # Arquitectura ARM64 para mejor rendimiento/precio
  timeout       = 60
  memory_size   = 1024
  tags          = local.common_tags

  environment {
    variables = {
      API_URL      = var.backend_api_url
      API_KEY      = var.internal_api_key
      S3_BUCKET    = aws_s3_bucket.s3_uploads.id
      NODE_ENV     = var.environment
      WEBP_QUALITY = var.webp_quality
    }
  }

  source_code_hash = data.archive_file.lambda_zip.output_base64sha256
}

# Configuración del Trigger: cada mensaje de SQS ejecuta la Lambda
resource "aws_lambda_event_source_mapping" "sqs_trigger" {
  event_source_arn = aws_sqs_queue.image_processing_queue.arn
  function_name    = aws_lambda_function.image_processor.arn
  batch_size       = 1 # Procesamos de una en una para evitar fallos masivos
}
