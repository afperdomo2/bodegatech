variable "org_name" {
  type        = string
  description = "Nombre de la organización a la que pertenecen los recursos"
}

variable "project_name" {
  type        = string
  description = "Nombre del proyecto al que pertenecen los recursos"
}

variable "environment" {
  type        = string
  description = "Entorno de despliegue (dev, staging, prod)"

  validation {
    condition     = contains(["dev", "staging", "prod"], var.environment)
    error_message = "environment debe ser dev, staging o prod"
  }
}

variable "backend_api_url" {
  type        = string
  description = "URL base del backend Spring Boot a la que la Lambda enviará las imágenes procesadas"

  validation {
    condition     = startswith(var.backend_api_url, "http://") || startswith(var.backend_api_url, "https://")
    error_message = "backend_api_url debe iniciar con http:// o https://"
  }
}

variable "internal_api_key" {
  type        = string
  description = "Clave secreta para que la Lambda se autentique con el backend Spring Boot"
  sensitive   = true

  validation {
    condition     = length(var.internal_api_key) > 0
    error_message = "internal_api_key no puede estar vacía"
  }
}

variable "allowed_origins" {
  type        = list(string)
  description = "Orígenes permitidos por CORS en el bucket S3"

  validation {
    condition     = length(var.allowed_origins) > 0
    error_message = "allowed_origins debe contener al menos un origen"
  }
}

variable "force_destroy" {
  type        = bool
  default     = false
  description = "Permite destruir el bucket S3 aunque contenga objetos. Usar solo en entornos no productivos"
}

variable "webp_quality" {
  type        = number
  default     = 80
  description = "Calidad de compresión WebP para thumbnails y medium (1-100)"

  validation {
    condition     = var.webp_quality >= 1 && var.webp_quality <= 100
    error_message = "webp_quality debe estar entre 1 y 100"
  }
}

variable "sns_topic_arn" {
  type        = string
  default     = ""
  description = "ARN del topic SNS para notificaciones de alarmas (opcional)"
}

variable "log_retention_days" {
  type        = number
  default     = 14
  description = "Días de retención de los logs de CloudWatch"

  validation {
    condition     = var.log_retention_days >= 1 && var.log_retention_days <= 3653
    error_message = "log_retention_days debe estar entre 1 y 3653"
  }
}

variable "package_excludes" {
  type        = list(string)
  default     = []
  description = "Patrones glob a excluir del ZIP de la Lambda (relativos a lambda/). Por defecto no se excluye nada."
}
