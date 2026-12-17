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
    id         = "ocid1.instance.oc1.sa-bogota-1.mockticketing"
    private_ip = "10.71.1.10"
    public_ip  = "192.0.2.20"
  }
}

run "private_pilot_outputs" {
  command = plan

  assert {
    condition     = output.compartment_name == "ticketing-portfolio"
    error_message = "OUT-01: Unexpected compartment name."
  }

  assert {
    condition     = output.instance_id == "ocid1.instance.oc1.sa-bogota-1.mockticketing"
    error_message = "OUT-02: Unexpected instance identifier."
  }

  assert {
    condition     = output.instance_private_ip == "10.71.1.10"
    error_message = "OUT-03: Unexpected private IPv4."
  }

  assert {
    condition     = output.instance_public_ip == null
    error_message = "OUT-04: Public IPv4 output must be null when disabled."
  }

  assert {
    condition     = output.vcn_id == "ocid1.vcn.oc1.sa-bogota-1.mockticketing"
    error_message = "OUT-05: Unexpected VCN identifier."
  }

  assert {
    condition     = output.subnet_id == "ocid1.subnet.oc1.sa-bogota-1.mockticketing"
    error_message = "OUT-06: Unexpected subnet identifier."
  }

  assert {
    condition     = output.nsg_id == "ocid1.networksecuritygroup.oc1.sa-bogota-1.mockticketing"
    error_message = "OUT-07: Unexpected NSG identifier."
  }

  assert {
    condition     = output.data_volume_id == null
    error_message = "OUT-08: Data volume output must be null when disabled."
  }

  assert {
    condition     = output.ssh_username == "ubuntu"
    error_message = "OUT-09: Unexpected SSH username."
  }
}

run "optional_resource_outputs" {
  command = plan

  variables {
    enable_public_ipv4 = true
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
    condition     = output.instance_public_ip == "192.0.2.20"
    error_message = "OUT-10: Unexpected enabled public IPv4."
  }

  assert {
    condition     = output.data_volume_id == "ocid1.volume.oc1.sa-bogota-1.mockticketing"
    error_message = "OUT-11: Unexpected dedicated volume identifier."
  }
}
