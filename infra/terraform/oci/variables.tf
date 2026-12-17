variable "tenancy_ocid" {
  description = "OCID of the OCI tenancy."
  type        = string

  validation {
    condition     = startswith(var.tenancy_ocid, "ocid1.tenancy.")
    error_message = "A valid tenancy OCID is required."
  }
}
