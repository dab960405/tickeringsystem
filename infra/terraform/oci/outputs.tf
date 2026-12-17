output "compartment_name" {
  description = "Existing Ticketing compartment."
  value       = one(data.oci_identity_compartments.ticketing.compartments).name
}

output "instance_id" {
  description = "OCID of the Ticketing compute instance."
  value       = oci_core_instance.ticketing.id
}

output "instance_private_ip" {
  description = "Private IPv4 address of the compute instance."
  value       = oci_core_instance.ticketing.private_ip
  sensitive   = true
}

output "instance_public_ip" {
  description = "Ephemeral public IPv4 when explicitly enabled."
  value       = var.enable_public_ipv4 ? oci_core_instance.ticketing.public_ip : null
  sensitive   = true
}

output "vcn_id" {
  description = "OCID of the Ticketing virtual cloud network."
  value       = oci_core_vcn.ticketing.id
}

output "subnet_id" {
  description = "OCID of the Ticketing subnet."
  value       = oci_core_subnet.ticketing_public.id
}

output "nsg_id" {
  description = "OCID of the compute network security group."
  value       = oci_core_network_security_group.ticketing_compute.id
}

output "data_volume_id" {
  description = "OCID of the dedicated data volume when enabled."
  value       = one(oci_core_volume.ticketing_data[*].id)
}

output "ssh_username" {
  description = "Expected SSH username for the approved Ubuntu image."
  value       = "ubuntu"
}
