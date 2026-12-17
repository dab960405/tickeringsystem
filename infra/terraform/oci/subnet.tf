resource "oci_core_subnet" "ticketing_public" {
  compartment_id             = local.compartment_ocid
  vcn_id                     = oci_core_vcn.ticketing.id
  display_name               = "ticketing-public-subnet"
  cidr_block                 = "10.71.1.0/24"
  dns_label                  = "public"
  prohibit_public_ip_on_vnic = false

  route_table_id = oci_core_route_table.ticketing_public.id

  security_list_ids = [
    oci_core_security_list.ticketing_public.id
  ]
}
