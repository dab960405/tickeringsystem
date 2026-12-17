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

override_resource {
  target          = oci_core_instance.ticketing
  override_during = plan

  values = {
    id = "ocid1.instance.oc1.sa-bogota-1.mockticketing"
  }
}

run "private_pilot_storage" {
  command = plan

  assert {
    condition = (
      var.enable_data_volume == false &&
      length(oci_core_volume.ticketing_data) == 0
    )
    error_message = "STO-01: Dedicated storage must be disabled by default."
  }

  assert {
    condition = (
      length(oci_core_volume_attachment.ticketing_data) == 0
    )
    error_message = "STO-02: No data volume attachment is expected."
  }
}

run "dedicated_data_volume" {
  command = plan

  variables {
    enable_data_volume = true
  }

  override_resource {
    target          = oci_core_volume.ticketing_data[0]
    override_during = plan

    values = {
      id = "ocid1.volume.oc1.sa-bogota-1.mockticketing"
    }
  }

  assert {
    condition = (
      length(oci_core_volume.ticketing_data) == 1 &&
      length(oci_core_volume_attachment.ticketing_data) == 1
    )
    error_message = "STO-03: Exactly one volume and attachment are required."
  }

  assert {
    condition = (
      tonumber(oci_core_volume.ticketing_data[0].size_in_gbs) == 50
    )
    error_message = "STO-04: Data volume capacity must be 50 GB."
  }

  assert {
    condition = (
      tonumber(oci_core_volume.ticketing_data[0].vpus_per_gb) == 10
    )
    error_message = "STO-05: Data volume must use 10 VPUs per GB."
  }

  assert {
    condition = (
      oci_core_volume.ticketing_data[0].availability_domain ==
      oci_core_instance.ticketing.availability_domain
    )
    error_message = "STO-06: Volume and instance must share the availability domain."
  }

  assert {
    condition = (
      oci_core_volume_attachment.ticketing_data[0].attachment_type ==
      "paravirtualized"
    )
    error_message = "STO-07: Attachment must be paravirtualized."
  }

  assert {
    condition = (
      tobool(
        oci_core_volume_attachment.ticketing_data[0].is_pv_encryption_in_transit_enabled
      ) == true
    )
    error_message = "STO-08: Encryption in transit must be enabled."
  }

  assert {
    condition = (
      tobool(oci_core_volume_attachment.ticketing_data[0].is_read_only) == false &&
      tobool(oci_core_volume_attachment.ticketing_data[0].is_shareable) == false
    )
    error_message = "STO-09: Volume must be writable and non-shareable."
  }

  assert {
    condition = (
      oci_core_volume_attachment.ticketing_data[0].instance_id ==
      oci_core_instance.ticketing.id &&
      oci_core_volume_attachment.ticketing_data[0].volume_id ==
      oci_core_volume.ticketing_data[0].id
    )
    error_message = "STO-10: Attachment must reference the correct instance and volume."
  }
}
