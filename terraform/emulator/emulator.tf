# Override que run.sh copia a environments/dev/zz_emulator_override.tf mientras
# se trabaja contra el emulador local (los *_override.tf están gitignorados).

terraform {
  # El state remoto real (S3) no se toca desde el emulador.
  backend "local" {}
}

provider "aws" {
  # El provider v6 pide el account id a STS y, cuando lo conoce, usa S3 Control
  # para los tags del bucket. S3 Control va a un host con el account id como
  # prefijo (000000000000.127.0.0.1), que no existe. Se desactiva esa consulta
  # para que use GetBucketTagging/PutBucketTagging.
  skip_credentials_validation = true
  skip_metadata_api_check     = true
  skip_requesting_account_id  = true
  s3_use_path_style           = true
}

module "image_processing" {
  # El emulador responde HTTP 413 a CreateFunction cuando el paquete supera
  # ~16 MiB (github.com/aws/aws-emulator/issues/468). Los binarios nativos de
  # sharp (@img, 32 MB sin comprimir) son los que disparan el tamaño; en AWS
  # siguen siendo necesarios, así que solo se excluyen en este override.
  package_excludes = ["node_modules/@img/**"]
}
