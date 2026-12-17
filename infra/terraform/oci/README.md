# Ticketing OCI Infrastructure

## 1. Purpose and scope

This Terraform root module defines the Oracle Cloud
Infrastructure resources required for the Ticketing
portfolio deployment.

The implementation follows ADR-033 and the Phase 7
infrastructure preparation process.

The current scope is infrastructure preparation,
validation, and planning.

Resource provisioning and public application exposure
require separate explicit approval.

## 2. Architecture

| Component | Configuration |
|---|---|
| Cloud provider | Oracle Cloud Infrastructure |
| Region | sa-bogota-1 |
| Compartment | ticketing-portfolio |
| VCN | 10.71.0.0/16 |
| Public subnet | 10.71.1.0/24 |
| Compute shape | VM.Standard.A1.Flex |
| Architecture | ARM64 |
| OCPUs | 2 |
| Memory | 8 GB |
| Operating system | Ubuntu Server 24.04 LTS |
| Image | Canonical-Ubuntu-24.04-aarch64-2026.11.05-0 |
| Boot volume | 50 GB, 10 VPU/GB |
| Optional data volume | 50 GB, 10 VPU/GB |
| Public IPv4 | Explicit activation required |
| Public application access | Cloudflare Tunnel, disabled by default |

The existing compartment is discovered through a
read-only Terraform data source.

The platform image is pinned to an approved OCID.

Application containers will be configured separately
using Ansible and approved container images.

## 3. Repository structure

| File | Responsibility |
|---|---|
| versions.tf | Terraform and provider requirements |
| providers.tf | Explicit OCI authentication |
| variables.tf | Shared infrastructure inputs |
| data.tf | Existing compartment discovery |
| network.tf | VCN, internet gateway, and routing |
| subnet.tf | Regional subnet |
| security.tf | Custom security list |
| nsg.tf | Compute network security group |
| cloudflare.tf | Conditional tunnel egress |
| compute.tf | ARM64 compute instance |
| storage.tf | Conditional persistent data volume |
| outputs.tf | Infrastructure outputs |
| terraform.tfvars.example | Safe configuration template |
| ticketing-tf.sh | Restricted operational wrapper |
| .terraform.lock.hcl | Provider dependency lock |
| tests/ | Automated infrastructure tests |

## 4. Prerequisites

The validated operator environment is Ubuntu 24.04
running under WSL.

Required tools:

- Terraform 1.17.3.
- OCI provider 9.16.0.
- Bash.
- Python 3.
- OpenSSH.
- OCI CLI for discovery and operational verification.
- jq for structured inspection.

Required local credentials:

- OCI configuration: ~/.oci/config
- OCI profile: TICKETING
- Encrypted API key: ~/.oci/ticketing_api_key.pem
- SSH public key: ~/.ssh/ticketing_oci_ed25519.pub

Private credentials must never be committed.

The OCI configuration and private API key must use
file permissions 600.

The dependency lock file must be version controlled.

## 5. Initialization

From this directory:

    umask 077
    terraform init -backend=false -input=false

The provider is installed on the operator workstation.
Its architecture is independent of the ARM64 instance.

## 6. Authorized operations

Validate the configuration:

    ./ticketing-tf.sh validate

Run the automated infrastructure tests:

    ./ticketing-tf.sh test

Generate a speculative infrastructure plan:

    ./ticketing-tf.sh plan

Plan the private pilot with an ephemeral public IPv4:

    ./ticketing-tf.sh plan --public-ipv4

The public IPv4 option requires prior cost verification.

The planning commands request the current operator
public IPv4 CIDR and the API key passphrase.

No plan is saved by the current wrapper.

Apply, destroy, import, and arbitrary Terraform
arguments are rejected by the wrapper.

The wrapper is an operational safeguard, not an IAM
security boundary.

## 7. Configuration

The safe configuration defaults are:

    enable_public_ipv4       = false
    enable_cloudflare_tunnel = false
    enable_data_volume       = false

The private pilot requires an explicitly approved
public IPv4 for direct SSH administration.

Cloudflare and dedicated storage remain disabled
during the initial pilot.

The current wrapper intentionally does not support
enabling either of those features.

Automatically loaded tfvars files are rejected by
the operational wrapper.

The example variable file is documentation only.
Do not copy it into terraform.tfvars when using
the wrapper.

## 8. Authentication

Terraform uses explicitly configured OCI provider
authentication attributes.

Automatic profile-based provider authentication
failed during the laboratory verification.

Explicit authentication was verified successfully
against the existing Ticketing compartment.

The original encrypted RSA key is retained.

The API key passphrase is supplied through a
sensitive, ephemeral Terraform variable.

The passphrase is not intentionally written to disk.

Runtime environment variables are process-scoped
and must still be treated as sensitive.

## 9. Network security

The subnet uses a custom security list rather than
the default OCI security list.

The baseline configuration permits:

- Stateful SSH from the authorized operator IPv4 /32.
- IPv4 Path MTU Discovery ICMP traffic.
- Outbound TCP ports 80 and 443.

Cloudflare Tunnel egress is disabled by default.

When explicitly enabled, it defines 40 outbound
rules for TCP and UDP port 7844 across 20 IPv4
destinations.

These destinations must be revalidated against
official Cloudflare documentation before publication.

No public application, database, broker, metrics,
or administration ingress rules are defined.

OCI link-local traffic requires separate host-level
security controls.

Host firewall configuration, Docker networking,
SSH hardening, and application exposure must be
verified during subsequent deployment stages.

## 10. Storage and lifecycle protection

The initial pilot uses a 50 GB boot volume.

An optional 50 GB dedicated data volume is defined
for a later approved deployment stage.

The dedicated volume uses a paravirtualized
attachment with encryption in transit enabled.

Compute and dedicated storage use prevent_destroy
lifecycle protection.

The instance is configured to preserve its boot
volume on termination.

These protections do not replace backups or
protect against every external deletion mechanism.

Disabling an existing dedicated data volume is
not an authorized teardown procedure.

Filesystem initialization, persistent mounting,
data migration, backups, and restoration are
outside the current Terraform scope.

## 11. Outputs and state protection

Infrastructure outputs include instance, network,
storage identifiers, and IP addresses.

IP address outputs are marked sensitive.

Sensitive Terraform values are not necessarily
encrypted in state files.

State files, saved plans, actual tfvars files,
and local provider artifacts must remain excluded
from Git.

The module currently uses Terraform's default
local state configuration.

State and plan access must be restricted to the
authorized operator.

## 12. Automated tests

The Terraform test suite uses mocked OCI providers.

Validated scenarios:

| Suite | Scenarios |
|---|---:|
| Security | 4 |
| Compute | 3 |
| Storage | 2 |
| Outputs | 2 |
| Total | 11 |

The scenarios cover 38 defined acceptance controls.

The latest verified result is:

    Success! 11 passed, 0 failed.

Mock tests do not verify physical cloud capacity,
real network connectivity, billing eligibility,
or runtime application behavior.

## 13. Cost constraints

The deployment target is zero out-of-pocket cost.

The conservative monthly compute budget is:

- 1,500 OCPU-hours.
- 9,000 GB-hours of memory.

For a 31-day month, the approved instance requires:

- 1,488 OCPU-hours.
- 5,952 GB-hours of memory.

The assumed combined block storage allowance
is 200 GB, subject to account eligibility.

The initial boot volume requires 50 GB.
The future dedicated volume adds 50 GB.

These figures are planning assumptions, not a
guarantee of billing eligibility.

Current account entitlements, resource usage,
volume performance charges, public IPv4 pricing,
and other applicable charges must be verified
before provisioning.

Paid upgrades are not authorized.

## 14. Provisioning gates

Before infrastructure provisioning:

1. Verify billing status and current free entitlements.
2. Confirm available quotas and existing consumption.
3. Verify image and shape availability.
4. Confirm the current operator public IPv4.
5. Review least-privilege deployment permissions.
6. Pass static validation and automated tests.
7. Generate and inspect the real Terraform plan.
8. Obtain explicit provisioning approval.

Public application exposure requires a separate
approval after private pilot acceptance.

## 15. Known limitations

The following remain unverified:

- Actual Ampere A1 capacity in the availability domain.
- Complete account-specific cost eligibility.
- SSH connectivity to the future instance.
- ARM64 application runtime compatibility.
- IMDSv2 compatibility and metadata hardening.
- Host firewall and Docker exposure controls.
- Storage mounting and backup restoration.
- Effective lifecycle protection against destructive plans.

No cloud resources have been provisioned by this
Terraform module during the preparation laboratory.


## 16. Real infrastructure planning evidence

The operational wrapper successfully authenticated
against OCI using the dedicated deployment identity.

The private pilot speculative plan was reviewed:

    Plan: 10 to add, 0 to change, 0 to destroy.

Public IPv4 was explicitly enabled for planning.
Cloudflare Tunnel and dedicated storage remained disabled.

The restricted provisioning IAM policy was subsequently
created and its six statements were verified.

Provisioning permission sufficiency, physical capacity,
and account-specific resource cost eligibility remain
subject to final verification.

No infrastructure has been applied.

See the LAB-OCI-06 evidence document in docs/phase-7/.
