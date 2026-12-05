output "vpc_id" {
  value       = aws_vpc.this.id
  description = "ID de la VPC"
}

output "public_subnet_ids" {
  value       = aws_subnet.public[*].id
  description = "Subredes públicas (ALB y tareas ECS)"
}

output "private_subnet_ids" {
  value       = aws_subnet.private[*].id
  description = "Subredes privadas (RDS)"
}

output "alb_security_group_id" {
  value       = aws_security_group.alb.id
  description = "Security group del ALB"
}

output "ecs_security_group_id" {
  value       = aws_security_group.ecs.id
  description = "Security group de las tareas ECS"
}

output "rds_security_group_id" {
  value       = aws_security_group.rds.id
  description = "Security group de RDS"
}
