variable "oci_user_ocid" {
  description = "OCID of the dedicated OCI deployment user."
  type        = string
}

variable "oci_fingerprint" {
  description = "Fingerprint of the OCI API signing key."
  type        = string
}

variable "oci_api_key_passphrase" {
  description = "Passphrase of the encrypted OCI API signing key."
  type        = string
  sensitive   = true
  ephemeral   = true
}

provider "oci" {
  auth                 = "APIKey"
  region               = "sa-bogota-1"
  tenancy_ocid         = var.tenancy_ocid
  user_ocid            = var.oci_user_ocid
  fingerprint          = var.oci_fingerprint
  private_key_path     = pathexpand("~/.oci/ticketing_api_key.pem")
  private_key_password = var.oci_api_key_passphrase
}
