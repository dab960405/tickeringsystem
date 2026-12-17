variable "ssh_public_key" {
  description = "Authorized Ed25519 public key for the Ticketing instance."
  type        = string
  nullable    = false

  validation {
    condition = can(regex(
      "^ssh-ed25519 [A-Za-z0-9+/]+={0,2}( [^\r\n]*)?$",
      trimspace(var.ssh_public_key)
    ))
    error_message = "A valid Ed25519 public key is required."
  }
}

variable "enable_public_ipv4" {
  description = "Assign an ephemeral public IPv4 after cost eligibility verification."
  type        = bool
  default     = false
  nullable    = false
}

locals {
  # Approved Canonical Ubuntu 24.04 ARM64 platform image.
  # Region: sa-bogota-1.
  # Image: Canonical-Ubuntu-24.04-aarch64-2026.11.05-0.
  ubuntu_arm64_image_id = "ocid1.image.oc1.sa-bogota-1.aaaaaaaaobcfjlo46myspm5zc4wbhjrlund3nrhidszes5fszljykozobmmq"
}

resource "oci_core_instance" "ticketing" {
  compartment_id      = local.compartment_ocid
  availability_domain = "fnPU:SA-BOGOTA-1-AD-1"
  display_name        = "ticketing-compute"
  shape               = "VM.Standard.A1.Flex"

  shape_config {
    ocpus         = 2
    memory_in_gbs = 8
  }

  source_details {
    source_type             = "image"
    source_id               = local.ubuntu_arm64_image_id
    boot_volume_size_in_gbs = 50
    boot_volume_vpus_per_gb = 10
  }

  create_vnic_details {
    subnet_id        = oci_core_subnet.ticketing_public.id
    assign_public_ip = var.enable_public_ipv4
    hostname_label   = "ticketing"

    nsg_ids = [
      oci_core_network_security_group.ticketing_compute.id
    ]

    skip_source_dest_check = false
  }

  metadata = {
    ssh_authorized_keys = trimspace(var.ssh_public_key)
  }

  preserve_boot_volume = true

  lifecycle {
    prevent_destroy = true
  }

  depends_on = [
    oci_core_network_security_group_security_rule.ssh,
    oci_core_network_security_group_security_rule.web_egress
  ]
}
