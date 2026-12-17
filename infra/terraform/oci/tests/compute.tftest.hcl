mock_provider "oci" {
  override_during = plan

  mock_data "oci_identity_compartments" {
    defaults = {
      compartments = [
        {
          id   = "ocid1.compartment.oc1..mockticketing"
          name = "ticketing-portfolio"
        }
      ]
    }
  }
}

# Deterministic computed identifiers for plan-only tests.
override_resource {
  target          = oci_core_vcn.ticketing
  override_during = plan

  values = {
    id = "ocid1.vcn.oc1.sa-bogota-1.mockticketing"
  }
}

override_resource {
  target          = oci_core_security_list.ticketing_public
  override_during = plan

  values = {
    id = "ocid1.securitylist.oc1.sa-bogota-1.mockticketing"
  }
}

variables {
  ssh_public_key         = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAINdamAGCsQq31Uv+08lkBzoO4XLz2qYjJa8CGmj3B1Ea test-only"
  tenancy_ocid           = "ocid1.tenancy.oc1..mocktenancy"
  oci_user_ocid          = "ocid1.user.oc1..mockuser"
  oci_fingerprint        = "00:00:00:00:00:00:00:00:00:00:00:00:00:00:00:00"
  oci_api_key_passphrase = "mock-only-not-a-secret"
  operator_ssh_cidr      = "192.0.2.10/32"
}

override_resource {
  target          = oci_core_subnet.ticketing_public
  override_during = plan

  values = {
    id = "ocid1.subnet.oc1.sa-bogota-1.mockticketing"
  }
}

override_resource {
  target          = oci_core_network_security_group.ticketing_compute
  override_during = plan

  values = {
    id = "ocid1.networksecuritygroup.oc1.sa-bogota-1.mockticketing"
  }
}

run "approved_compute_configuration" {
  command = plan

  assert {
    condition = (
      oci_core_instance.ticketing.shape == "VM.Standard.A1.Flex" &&
      oci_core_instance.ticketing.availability_domain == "fnPU:SA-BOGOTA-1-AD-1"
    )
    error_message = "CMP-01: Unexpected shape or availability domain."
  }

  assert {
    condition = (
      tonumber(one(oci_core_instance.ticketing.shape_config).ocpus) == 2 &&
      tonumber(one(oci_core_instance.ticketing.shape_config).memory_in_gbs) == 8
    )
    error_message = "CMP-02: Compute must use exactly 2 OCPUs and 8 GB RAM."
  }

  assert {
    condition = (
      one(oci_core_instance.ticketing.source_details).source_type == "image" &&
      one(oci_core_instance.ticketing.source_details).source_id == "ocid1.image.oc1.sa-bogota-1.aaaaaaaaobcfjlo46myspm5zc4wbhjrlund3nrhidszes5fszljykozobmmq"
    )
    error_message = "CMP-03: The approved ARM64 image must remain pinned."
  }

  assert {
    condition = (
      tonumber(one(oci_core_instance.ticketing.source_details).boot_volume_size_in_gbs) == 50 &&
      tonumber(one(oci_core_instance.ticketing.source_details).boot_volume_vpus_per_gb) == 10
    )
    error_message = "CMP-04: Boot volume must use 50 GB and 10 VPUs per GB."
  }

  assert {
    condition = (
      one(oci_core_instance.ticketing.create_vnic_details).subnet_id == oci_core_subnet.ticketing_public.id &&
      toset(one(oci_core_instance.ticketing.create_vnic_details).nsg_ids) ==
      toset([oci_core_network_security_group.ticketing_compute.id]) &&
      one(oci_core_instance.ticketing.create_vnic_details).skip_source_dest_check == false
    )
    error_message = "CMP-05: Compute must use the approved network and NSG."
  }

  assert {
    condition = (
      var.enable_public_ipv4 == false &&
      tobool(one(oci_core_instance.ticketing.create_vnic_details).assign_public_ip) == false
    )
    error_message = "CMP-06: Public IPv4 must be disabled by default."
  }

  assert {
    condition = (
      oci_core_instance.ticketing.metadata["ssh_authorized_keys"] ==
      trimspace(var.ssh_public_key)
    )
    error_message = "CMP-08: The authorized SSH public key must match the input."
  }

  assert {
    condition     = oci_core_instance.ticketing.preserve_boot_volume == true
    error_message = "CMP-10: Boot volume preservation must remain enabled."
  }
}

run "explicit_public_ipv4_activation" {
  command = plan

  variables {
    enable_public_ipv4 = true
  }

  assert {
    condition = (
      tobool(one(oci_core_instance.ticketing.create_vnic_details).assign_public_ip) == true &&
      var.enable_cloudflare_tunnel == false &&
      length(oci_core_network_security_group_security_rule.cloudflare_tcp) == 0 &&
      length(oci_core_network_security_group_security_rule.cloudflare_udp) == 0
    )
    error_message = "CMP-07: Public IPv4 must not implicitly enable Cloudflare."
  }
}

run "reject_incompatible_ssh_key" {
  command = plan

  variables {
    ssh_public_key = "invalid-ssh-key"
  }

  expect_failures = [
    var.ssh_public_key
  ]
}
