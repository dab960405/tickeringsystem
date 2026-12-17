resource "oci_core_security_list" "ticketing_public" {
  compartment_id = local.compartment_ocid
  vcn_id         = oci_core_vcn.ticketing.id
  display_name   = "ticketing-public-sl"

  ingress_security_rules {
    protocol    = "1"
    source      = "0.0.0.0/0"
    source_type = "CIDR_BLOCK"
    stateless   = false
    description = "IPv4 Path MTU Discovery"

    icmp_options {
      type = 3
      code = 4
    }
  }

  # Workload egress is managed exclusively by the compute NSG.
}
