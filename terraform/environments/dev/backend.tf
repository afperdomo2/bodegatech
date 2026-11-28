terraform {
  backend "s3" {
    bucket       = "afperdomocorp-bodegatech-tfstate"
    key          = "dev/terraform.tfstate"
    region       = "us-east-2"
    encrypt      = true
    use_lockfile = true
  }
}
