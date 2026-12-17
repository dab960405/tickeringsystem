data "oci_identity_compartments" "ticketing" {
  compartment_id = var.tenancy_ocid
  name           = "ticketing-portfolio"
  state          = "ACTIVE"

  lifecycle {
    postcondition {
      condition     = length(self.compartments) == 1
      error_message = "Exactly one active Ticketing compartment must exist."
    }
  }
}

locals {
  compartment_ocid = one(data.oci_identity_compartments.ticketing.compartments).id
}
