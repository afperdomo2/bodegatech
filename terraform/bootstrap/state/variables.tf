variable "region" {
  type        = string
  default     = "us-east-2"
  description = "Región de AWS donde se creará el bucket de state"
}

variable "state_bucket_name" {
  type        = string
  description = "Nombre globalmente único del bucket S3 para el state de Terraform"

  validation {
    condition     = can(regex("^[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]$", var.state_bucket_name))
    error_message = "state_bucket_name debe ser un nombre válido de bucket S3 (minúsculas, 3-63 caracteres)"
  }
}
