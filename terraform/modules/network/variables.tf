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
}

variable "vpc_cidr" {
  type        = string
  default     = "10.20.0.0/16"
  description = "Rango CIDR de la VPC"

  validation {
    condition     = can(cidrhost(var.vpc_cidr, 0))
    error_message = "vpc_cidr debe ser un CIDR IPv4 válido"
  }
}

variable "az_count" {
  type        = number
  default     = 2
  description = "Número de zonas de disponibilidad (2 para ALB y RDS)"

  validation {
    condition     = var.az_count == 2
    error_message = "az_count debe ser 2: el ALB exige al menos dos subredes en zonas distintas"
  }
}
