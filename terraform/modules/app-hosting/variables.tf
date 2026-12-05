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
  description = "Entorno de despliegue (staging, prod)"
}

variable "region" {
  type        = string
  description = "Región de AWS"
}

variable "vpc_id" {
  type        = string
  description = "VPC donde se despliega la aplicación"
}

variable "public_subnet_ids" {
  type        = list(string)
  description = "Subredes públicas para el ALB y las tareas ECS"
}

variable "private_subnet_ids" {
  type        = list(string)
  description = "Subredes privadas para RDS"
}

variable "alb_security_group_id" {
  type        = string
  description = "Security group del ALB"
}

variable "ecs_security_group_id" {
  type        = string
  description = "Security group de las tareas ECS"
}

variable "rds_security_group_id" {
  type        = string
  description = "Security group de RDS"
}

variable "images_bucket_name" {
  type        = string
  description = "Bucket S3 de imágenes que usa el backend"
}

variable "images_bucket_arn" {
  type        = string
  description = "ARN del bucket S3 de imágenes"
}

variable "domain_name" {
  type        = string
  description = "Dominio público de la app (SPA y API en el mismo origen)"

  validation {
    condition     = !startswith(var.domain_name, "http")
    error_message = "domain_name debe ser solo el host, sin esquema ni path"
  }
}

variable "certificate_arn" {
  type        = string
  description = "ARN del certificado ACM validado para domain_name"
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
  description = "Tareas por servicio ECS"

  validation {
    condition     = var.desired_count >= 0 && var.desired_count <= 10
    error_message = "desired_count debe estar entre 0 y 10"
  }
}

variable "api_cpu" {
  type        = number
  default     = 512
  description = "CPU de la tarea API (unidades de 1024 = 1 vCPU)"
}

variable "api_memory" {
  type        = number
  default     = 1024
  description = "Memoria de la tarea API (MiB)"
}

variable "spa_cpu" {
  type        = number
  default     = 256
  description = "CPU de la tarea SPA (unidades de 1024 = 1 vCPU)"
}

variable "spa_memory" {
  type        = number
  default     = 512
  description = "Memoria de la tarea SPA (MiB)"
}

variable "db_instance_class" {
  type        = string
  default     = "db.t4g.micro"
  description = "Clase de instancia RDS"
}

variable "db_allocated_storage" {
  type        = number
  default     = 20
  description = "Almacenamiento inicial de RDS en GB"
}

variable "db_name" {
  type        = string
  default     = "bodegatech"
  description = "Nombre de la base de datos"
}

variable "db_username" {
  type        = string
  default     = "bodegatech"
  description = "Usuario maestro de la base de datos"
}

variable "internal_api_key" {
  type        = string
  description = "Secreto compartido entre la Lambda y el backend"
  sensitive   = true
}

variable "admin_bootstrap_enabled" {
  type        = bool
  default     = false
  description = "Crea el primer ADMIN al arrancar (desactivar tras el primer boot)"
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

variable "cloudflare_proxied" {
  type        = bool
  default     = false
  description = "Si el DNS de Cloudflare va proxied (activa RATE_LIMIT_CLIENT_IP_HEADER)"
}

variable "log_retention_days" {
  type        = number
  default     = 14
  description = "Retención de los logs ECS en CloudWatch"
}
