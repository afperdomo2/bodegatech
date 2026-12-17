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

variable "domain_name" {
  type        = string
  description = "Dominio público de staging (SPA y API en el mismo origen), sin esquema"
}

variable "cloudflare_zone_id" {
  type        = string
  description = "ID de la zona de Cloudflare que contiene domain_name"
}

variable "cloudflare_api_token" {
  type        = string
  description = "API token de Cloudflare con Zone:DNS:Edit y Zone:Zone:Read"
  sensitive   = true
}

variable "cloudflare_proxied" {
  type        = bool
  default     = false
  description = "Si el registro de la app va proxied en Cloudflare"
}

variable "vpc_cidr" {
  type        = string
  default     = "10.20.0.0/16"
  description = "CIDR de la VPC de staging"
}

variable "internal_api_key" {
  type        = string
  description = "Clave secreta para que la Lambda se autentique con el backend de staging"
  sensitive   = true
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
  description = "Emails que reciben las alarmas de las imágenes. Lista vacía = sin SNS"
}

variable "log_retention_days" {
  type        = number
  default     = 14
  description = "Días de retención de los logs de CloudWatch"
}

variable "api_image_tag" {
  type        = string
  default     = "latest"
  description = "Tag de la imagen del backend en ECR"
}

variable "spa_image_tag" {
  type        = string
  default     = "latest"
  description = "Tag de la imagen de la SPA en ECR"
}

variable "desired_count" {
  type        = number
  default     = 1
  description = "Tareas por servicio ECS (0 para montar la infraestructura sin arrancar la app)"
}

variable "db_instance_class" {
  type        = string
  default     = "db.t4g.micro"
  description = "Clase de instancia RDS"
}

variable "admin_bootstrap_enabled" {
  type        = bool
  default     = false
  description = "Crea el primer ADMIN al arrancar; desactivar tras el primer boot"
}

variable "admin_name" {
  type        = string
  default     = "Administrador"
  description = "Nombre del admin inicial"
}

variable "admin_email" {
  type        = string
  default     = ""
  description = "Email del admin inicial (solo si admin_bootstrap_enabled)"
}
