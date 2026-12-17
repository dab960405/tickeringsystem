variable "enable_cloudflare_tunnel" {
  description = "Enable Cloudflare Tunnel egress after publication approval."
  type        = bool
  default     = false
  nullable    = false
}

locals {
  # Official global Cloudflare Tunnel IPv4 endpoints.
  # Verified: 2026-12-16.
  # https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/configure-tunnels/tunnel-with-firewall/

  cloudflare_tunnel_ipv4 = toset([
    # region1.v2.argotunnel.com
    "198.41.192.7/32",
    "198.41.192.27/32",
    "198.41.192.37/32",
    "198.41.192.47/32",
    "198.41.192.57/32",
    "198.41.192.67/32",
    "198.41.192.77/32",
    "198.41.192.107/32",
    "198.41.192.167/32",
    "198.41.192.227/32",

    # region2.v2.argotunnel.com
    "198.41.200.13/32",
    "198.41.200.23/32",
    "198.41.200.33/32",
    "198.41.200.43/32",
    "198.41.200.53/32",
    "198.41.200.63/32",
    "198.41.200.73/32",
    "198.41.200.113/32",
    "198.41.200.193/32",
    "198.41.200.233/32"
  ])

  cloudflare_egress_destinations = (
    var.enable_cloudflare_tunnel
    ? local.cloudflare_tunnel_ipv4
    : toset([])
  )
}

resource "oci_core_network_security_group_security_rule" "cloudflare_tcp" {
  for_each = local.cloudflare_egress_destinations

  network_security_group_id = oci_core_network_security_group.ticketing_compute.id
  direction                 = "EGRESS"
  protocol                  = "6"
  destination               = each.value
  destination_type          = "CIDR_BLOCK"
  stateless                 = false
  description               = "Cloudflare Tunnel HTTP2"

  tcp_options {
    destination_port_range {
      min = 7844
      max = 7844
    }
  }
}

resource "oci_core_network_security_group_security_rule" "cloudflare_udp" {
  for_each = local.cloudflare_egress_destinations

  network_security_group_id = oci_core_network_security_group.ticketing_compute.id
  direction                 = "EGRESS"
  protocol                  = "17"
  destination               = each.value
  destination_type          = "CIDR_BLOCK"
  stateless                 = false
  description               = "Cloudflare Tunnel QUIC"

  udp_options {
    destination_port_range {
      min = 7844
      max = 7844
    }
  }
}
