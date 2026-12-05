variable "region" {
  type        = string
  default     = "us-east-2"
  description = "Región de AWS donde se crearán los recursos"
}

variable "org_name" {
  type        = string
  default     = "afperdomocorp"
  description = "Nombre de la organización a la que pertenecen los recursos"
}

variable "project_name" {
  type        = string
  default     = "bodegatech"
  description = "Nombre del proyecto al que pertenecen los recursos"
}

variable "backend_api_url" {
  type        = string
  description = "URL base del backend Spring Boot de staging (pendiente de la fase de hosting)"

  validation {
    condition     = startswith(var.backend_api_url, "http://") || startswith(var.backend_api_url, "https://")
    error_message = "backend_api_url debe iniciar con http:// o https://"
  }
}

variable "internal_api_key" {
  type        = string
  description = "Clave secreta para que la Lambda se autentique con el backend de staging"
  sensitive   = true
}

variable "allowed_origins" {
  type        = list(string)
  description = "Orígenes permitidos por CORS en el bucket S3 (dominio de staging)"
}

variable "webp_quality" {
  type        = number
  default     = 80
  description = "Calidad de compresión WebP (1-100)"

  validation {
    condition     = var.webp_quality >= 1 && var.webp_quality <= 100
    error_message = "webp_quality debe estar entre 1 y 100"
  }
}

variable "alarm_emails" {
  type        = list(string)
  default     = []
  description = "Emails que reciben las alarmas de staging. Lista vacía = no se crea SNS. No versionar: va en terraform.tfvars"
}

variable "log_retention_days" {
  type        = number
  default     = 14
  description = "Días de retención de los logs de CloudWatch"
}
