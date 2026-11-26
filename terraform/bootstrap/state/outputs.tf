output "state_bucket_name" {
  value       = aws_s3_bucket.tfstate.bucket
  description = "Nombre del bucket S3 usado para el state de Terraform"
}

output "state_bucket_arn" {
  value       = aws_s3_bucket.tfstate.arn
  description = "ARN del bucket S3 usado para el state de Terraform"
}
