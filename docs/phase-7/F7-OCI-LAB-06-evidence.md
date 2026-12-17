# LAB-OCI-06 - Terraform Preparation Evidence

## Status

Preparation and speculative planning validated.
Infrastructure provisioning is not yet authorized.

## Technical baseline

- Region: sa-bogota-1.
- Compartment: ticketing-portfolio.
- Terraform: 1.17.3.
- OCI provider: 9.16.0.
- Compute: VM.Standard.A1.Flex.
- Capacity: 2 OCPUs and 8 GB RAM.
- Image: Canonical-Ubuntu-24.04-aarch64-2026.11.05-0.
- Boot volume: 50 GB, 10 VPU/GB.
- Optional data volume: disabled during the pilot.
- Cloudflare Tunnel: disabled during the pilot.
- Public IPv4: explicitly enabled for pilot planning.

## Verification results

| Verification | Result |
|---|---|
| Terraform formatting | PASS |
| Static configuration validation | PASS |
| Security tests | 4/4 PASS |
| Compute tests | 3/3 PASS |
| Storage tests | 2/2 PASS |
| Output tests | 2/2 PASS |
| Total automated scenarios | 11/11 PASS |
| Defined acceptance controls | 38 |
| Operational wrapper restrictions | 4/4 PASS |
| Module file inventory | 20/20 PASS |
| Sensitive artifact exclusion | 11/11 PASS |
| Real OCI authentication | PASS |
| Speculative infrastructure plan | PASS |
| Plan inventory review | PASS |
| IAM policy statement verification | PASS |

## Real plan summary

    Plan: 10 to add, 0 to change, 0 to destroy.

| Resource | Quantity |
|---|---:|
| Virtual cloud network | 1 |
| Internet gateway | 1 |
| Route table | 1 |
| Subnet | 1 |
| Security list | 1 |
| Network security group | 1 |
| Network security group rules | 3 |
| Compute instance | 1 |
| Total | 10 |

The plan was speculative and was not applied.

## IAM

The dedicated deployment user belongs to
ticketing-deployers.

The original ticketing-discovery-policy was retained.

The independent ticketing-provisioning-policy was
created with six verified statements, scoped to the
ticketing-portfolio compartment.

Write permissions are restricted to approved API
operations.

IAM policy sufficiency during actual resource creation
has not yet been demonstrated.

## Economic constraints

- Account plan: Free Tier.
- Account type: Promo.
- Subscription commitment: USD 0.
- Paid upgrades are not authorized.
- Target monthly out-of-pocket cost: USD 0.

The conservative 31-day compute estimate is:

- 1,488 OCPU-hours.
- 5,952 GB-hours of memory.
- 50 GB initial block storage.

Actual resource eligibility and available quota must
be verified before provisioning.

## Outstanding gates

- Final account-specific economic verification.
- Current resource consumption and quota verification.
- Review of the final executable Terraform plan.
- Explicit provisioning authorization.
- Physical Ampere A1 capacity.
- Runtime ARM64 compatibility.
- SSH connectivity and host hardening.
- Application deployment and private pilot acceptance.
- Persistent storage and backup restoration.
- Separate public exposure authorization.

## Evidence protection

No private keys, passphrases, personal IP addresses,
account identifiers, or payment details are included
in this evidence document.

## Final result

Infrastructure preparation is validated locally.
The speculative cloud plan is conformant.

Resources provisioned by Terraform: 0.

Apply authorization: NOT GRANTED.
