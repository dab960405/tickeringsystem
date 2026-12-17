variable "operator_ssh_cidr" {
  description = "Current public IPv4 address of the authorized SSH operator."
  type        = string
  nullable    = false

  validation {
    condition = (
      can(cidrnetmask(var.operator_ssh_cidr)) &&
      endswith(var.operator_ssh_cidr, "/32")
    )
    error_message = "The SSH source must be a single IPv4 address with a /32 prefix."
  }
}

resource "oci_core_network_security_group" "ticketing_compute" {
  compartment_id = local.compartment_ocid
  vcn_id         = oci_core_vcn.ticketing.id
  display_name   = "ticketing-compute-nsg"
}

resource "oci_core_network_security_group_security_rule" "ssh" {
  network_security_group_id = oci_core_network_security_group.ticketing_compute.id
  direction                 = "INGRESS"
  protocol                  = "6"
  source                    = var.operator_ssh_cidr
  source_type               = "CIDR_BLOCK"
  stateless                 = false
  description               = "SSH from the authorized operator only"

  tcp_options {
    destination_port_range {
      min = 22
      max = 22
    }
  }
}

resource "oci_core_network_security_group_security_rule" "web_egress" {
  for_each = toset(["80", "443"])

  network_security_group_id = oci_core_network_security_group.ticketing_compute.id
  direction                 = "EGRESS"
  protocol                  = "6"
  destination               = "0.0.0.0/0"
  destination_type          = "CIDR_BLOCK"
  stateless                 = false
  description               = "Outbound web traffic on TCP ${each.key}"

  tcp_options {
    destination_port_range {
      min = tonumber(each.key)
      max = tonumber(each.key)
    }
  }
}
