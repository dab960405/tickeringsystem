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

run "private_pilot_security" {
  command = plan

  assert {
    condition = (
      var.enable_cloudflare_tunnel == false &&
      length(oci_core_network_security_group_security_rule.cloudflare_tcp) == 0 &&
      length(oci_core_network_security_group_security_rule.cloudflare_udp) == 0
    )
    error_message = "SEC-01: Cloudflare must be disabled by default."
  }

  assert {
    condition = (
      oci_core_network_security_group_security_rule.ssh.source == "192.0.2.10/32" &&
      oci_core_network_security_group_security_rule.ssh.direction == "INGRESS" &&
      oci_core_network_security_group_security_rule.ssh.protocol == "6" &&
      oci_core_network_security_group_security_rule.ssh.stateless == false &&
      one(one(oci_core_network_security_group_security_rule.ssh.tcp_options).destination_port_range).min == 22 &&
      one(one(oci_core_network_security_group_security_rule.ssh.tcp_options).destination_port_range).max == 22
    )
    error_message = "SEC-02: SSH must be restricted to TCP 22 and the operator IPv4."
  }

  assert {
    condition = (
      toset(keys(oci_core_network_security_group_security_rule.web_egress)) == toset(["80", "443"]) &&
      alltrue([
        for port, rule in oci_core_network_security_group_security_rule.web_egress :
        rule.direction == "EGRESS" &&
        rule.protocol == "6" &&
        rule.destination == "0.0.0.0/0" &&
        rule.stateless == false &&
        one(one(rule.tcp_options).destination_port_range).min == tonumber(port) &&
        one(one(rule.tcp_options).destination_port_range).max == tonumber(port)
      ])
    )
    error_message = "SEC-03: Only TCP 80 and 443 web egress is expected."
  }

  assert {
    condition = (
      toset(oci_core_subnet.ticketing_public.security_list_ids) ==
      toset([oci_core_security_list.ticketing_public.id]) &&
      length(oci_core_security_list.ticketing_public.ingress_security_rules) == 1 &&
      try(length(oci_core_security_list.ticketing_public.egress_security_rules), 0) == 0 &&
      one(oci_core_security_list.ticketing_public.ingress_security_rules).protocol == "1" &&
      one(one(oci_core_security_list.ticketing_public.ingress_security_rules).icmp_options).type == 3 &&
      one(one(oci_core_security_list.ticketing_public.ingress_security_rules).icmp_options).code == 4
    )
    error_message = "SEC-04: The subnet must use the restricted custom security list."
  }
}

run "cloudflare_enabled_security" {
  command = plan

  variables {
    enable_cloudflare_tunnel = true
  }

  assert {
    condition = (
      length(oci_core_network_security_group_security_rule.cloudflare_tcp) == 20 &&
      length(oci_core_network_security_group_security_rule.cloudflare_udp) == 20 &&
      toset(keys(oci_core_network_security_group_security_rule.cloudflare_tcp)) == local.cloudflare_tunnel_ipv4 &&
      toset(keys(oci_core_network_security_group_security_rule.cloudflare_udp)) == local.cloudflare_tunnel_ipv4
    )
    error_message = "SEC-05: Exactly 40 Cloudflare egress rules are required."
  }

  assert {
    condition = alltrue([
      for destination, rule in oci_core_network_security_group_security_rule.cloudflare_tcp :
      rule.direction == "EGRESS" &&
      rule.protocol == "6" &&
      rule.destination == destination &&
      rule.stateless == false &&
      endswith(destination, "/32") &&
      one(one(rule.tcp_options).destination_port_range).min == 7844 &&
      one(one(rule.tcp_options).destination_port_range).max == 7844
    ])
    error_message = "SEC-05: Invalid Cloudflare TCP egress rule."
  }

  assert {
    condition = alltrue([
      for destination, rule in oci_core_network_security_group_security_rule.cloudflare_udp :
      rule.direction == "EGRESS" &&
      rule.protocol == "17" &&
      rule.destination == destination &&
      rule.stateless == false &&
      endswith(destination, "/32") &&
      one(one(rule.udp_options).destination_port_range).min == 7844 &&
      one(one(rule.udp_options).destination_port_range).max == 7844
    ])
    error_message = "SEC-05: Invalid Cloudflare UDP egress rule."
  }
}

run "reject_unrestricted_ssh" {
  command = plan

  variables {
    operator_ssh_cidr = "0.0.0.0/0"
  }

  expect_failures = [
    var.operator_ssh_cidr
  ]
}

run "reject_ipv6_ssh" {
  command = plan

  variables {
    operator_ssh_cidr = "2001:db8::1/128"
  }

  expect_failures = [
    var.operator_ssh_cidr
  ]
}
