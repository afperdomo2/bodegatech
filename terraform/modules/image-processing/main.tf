# Módulo image-processing (S3 + SQS + Lambda + CloudWatch).
#
# Los recursos están agrupados por dominio:
#   s3.tf         bucket, CORS, access block, bucket policy y notificación a SQS
#   sqs.tf        cola principal, DLQ y policy que permite a S3 publicar
#   iam.tf        rol de ejecución de la Lambda y su política
#   lambda.tf     dependencias, empaquetado, función y event source mapping
#   sns.tf        topic de alarmas y suscripciones por email
#   cloudwatch.tf log group y metric filters
#   alarms.tf     alarmas de errores, DLQ, duración y backlog
#
# Terraform trata todos los .tf del directorio como un solo módulo: este archivo
# no necesita contener recursos y las direcciones (aws_s3_bucket.s3_uploads, …)
# no dependen del archivo donde estén declaradas.
