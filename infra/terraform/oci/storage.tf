variable "enable_data_volume" {
  description = "Provision the dedicated data volume after explicit approval."
  type        = bool
  default     = false
  nullable    = false
}

resource "oci_core_volume" "ticketing_data" {
  count = var.enable_data_volume ? 1 : 0

  compartment_id      = local.compartment_ocid
  availability_domain = oci_core_instance.ticketing.availability_domain
  display_name        = "ticketing-data-volume"

  size_in_gbs = 50
  vpus_per_gb = 10

  lifecycle {
    prevent_destroy = true
  }
}

resource "oci_core_volume_attachment" "ticketing_data" {
  count = var.enable_data_volume ? 1 : 0

  attachment_type = "paravirtualized"
  display_name    = "ticketing-data-attachment"

  instance_id = oci_core_instance.ticketing.id
  volume_id   = oci_core_volume.ticketing_data[count.index].id

  is_read_only                        = false
  is_shareable                        = false
  is_pv_encryption_in_transit_enabled = true
}
