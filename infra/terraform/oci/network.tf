resource "oci_core_vcn" "ticketing" {
  compartment_id = local.compartment_ocid
  display_name   = "ticketing-vcn"
  cidr_blocks    = ["10.71.0.0/16"]
  dns_label      = "ticketing"
  is_ipv6enabled = false
}

resource "oci_core_internet_gateway" "ticketing" {
  compartment_id = local.compartment_ocid
  vcn_id         = oci_core_vcn.ticketing.id
  display_name   = "ticketing-igw"
  enabled        = true
}

resource "oci_core_route_table" "ticketing_public" {
  compartment_id = local.compartment_ocid
  vcn_id         = oci_core_vcn.ticketing.id
  display_name   = "ticketing-public-rt"

  route_rules {
    destination       = "0.0.0.0/0"
    destination_type  = "CIDR_BLOCK"
    network_entity_id = oci_core_internet_gateway.ticketing.id
    description       = "Internet connectivity"
  }
}
