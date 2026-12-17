terraform {
  backend "s3" {
    bucket       = "afperdomocorp-bodegatech-tfstate"
    key          = "staging/terraform.tfstate"
    region       = "us-east-2"
    encrypt      = true
    use_lockfile = true
  }
}
