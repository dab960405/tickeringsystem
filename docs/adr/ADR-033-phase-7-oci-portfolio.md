# ADR-033 — Phase 7 cost-zero OCI portfolio deployment

- **Date:** 2026-12-13 (America/Bogota).
- **Status:** Owner-selected architectural direction; preparation authorized. Detailed design, resource provisioning and publication are separate pending gates.
- **Provenance:** Consolidated from the owner's OCI deployment decisions, the cost-zero deployment manual and recorded console/terminal checks. This is a newly versioned reconstruction, not a recovered verbatim Codex ADR.
- **Baseline:** `main@2b11e1e9f2129dd82d2eab4a095b8e44fade6bba`. Supersedes ADR-032 as the active deployment plan; no other provider is an active implementation target.
- **Scope:** Deployment architecture and documentation only. Phases 0–6 remain closed; no domain, API, migration or runtime change is approved by this record.

## Context and decision

The existing full local Ticketing stack has verified functional and recovery evidence. The portfolio objective is to make the complete simulated purchase experience available over HTTPS for a desired 6–24 months without out-of-pocket expenditure. Prefer temporary unavailability over an unexpected bill. Neither uninterrupted availability nor future free-tier terms are guaranteed.

Select OCI Always Free as the primary path, with a private pilot before any public release. The home region is Colombia Central (Bogota), `sa-bogota-1`. The candidate is one `VM.Standard.A1.Flex` ARM64 host with 2 OCPU, Ubuntu Server 24.04 LTS aarch64 and 8 GB initial RAM in the manual; 12 GB is the later target, conditional on exact eligibility, cost and capacity. Final sizing and image identifier require approval. Do not create a paid instance or upgrade the account to PAYG.

Preserve both Spring Boot services, PostgreSQL, Redis, Kafka, MongoDB, Prometheus, Grafana, Angular and the server-side simulated payment functionality. Keep local Compose as a regression reference. Do not introduce managed substitutions or change message, payment, authorization, recovery or consistency contracts merely to deploy.

## Proposed implementation choices pending detailed design

| Layer | Candidate / constraint |
| --- | --- |
| Infrastructure | Terraform OCI; scoped compartment; dedicated VCN, public subnet and internet gateway; verify non-overlap and free IPv4; no paid network components |
| Identity | Dedicated least-privilege operator credentials; restricted SSH /32; protected local credentials and Terraform state; no public DB, broker, API, metrics or admin listeners |
| Configuration | Ansible from WSL; Docker Engine and Compose; idempotent bootstrap and persistence |
| Storage | 50 GB boot volume for pilot and proposed 50 GB dedicated data volume before publication; verify total free limits, performance, mounting and permissions |
| Delivery | Preserve existing automatic CI; candidate GitHub Actions release and GHCR by immutable digest, manual promotion; registry visibility and credentials subject to review; no automatic cloud deployment and no compilation on small VM |
| Frontend | Angular static bundle, Nginx and reviewed Python WSGI gateway; do not publish development server or development accounts |
| Exposure | Cloudflare Free Tunnel, domain benefit and HTTPS, conditional on eligibility and review; no anonymous public access before approval |
| Operations | Prometheus/Grafana, bounded log retention, consistent encrypted backups and tested restore; private object storage and offline copy are candidates |
| Lifecycle | Persist synthetic demo state across ordinary restarts; documented rollback, suspension and reviewed retirement; destroy only authorized project resources |

## Evidence and limits

- Account access and MFA checked; Free Trial banner observed. Final billing activation and permanent resource eligibility still need confirmation.
- Regional A1 trial service limits: 16 OCPU / 96 GB, usage zero. These are not permanent free entitlements. AD limits were dynamic; physical capacity remains unknown. Free block-storage limit 200 GB, usage zero; regional and AD observations are not additive.
- Planning ceiling from the specific Free Tier documentation reviewed in the project: 1,500 OCPU-hours and 9,000 GB-hours per month, subject to revalidation (other Oracle documentation has conflicting figures). A 31-day month at 2 OCPU / 12 GB requires 1,488 OCPU-hours / 8,928 GB-hours; at 8 GB requires 5,952 GB-hours. Count all tenancy usage, storage, backups, networking and other services; no spending is authorized by this calculation.
- All seven exact external references have Linux ARM64 manifests. The three pinned references resolve to multi-platform indices/lists. Both existing Spring Boot JARs include Linux aarch64 Zstd JNI, LZ4 and Snappy libraries. Angular static output and Python standard-library imports were inspected. Temurin build annotations differ between AMD64 and ARM64. Runtime compatibility, native library loading, MongoDB CPU features, performance and recovery on OCI remain unverified.
- No OCI infrastructure, release, cloud functional test or public service has been created or validated.

## Alternatives and trade-offs

A single free ARM64 instance retains the verified stack with low operational complexity but has no high availability and depends on quota, capacity, reclamation policy and self-managed patching. Managed services or a multi-host topology add cost or compatibility work; they are outside the current target. If no cost-zero path is demonstrable, suspend the initiative rather than silently switching providers or paying.

## Authorization and follow-up

Follow [F7-00](../phase-7/F7-00-entry.md). Keep the owner-approved zero-spend constraint, existing CI gates, protected secrets, exact release identity, functional purchase/recovery tests and separate approval of infrastructure and public exposure. Validate actual provider documentation, account eligibility, worst-month cost, IAM, network and plan before apply. Verify native runtime, security, restore and actual consumption before public acceptance. No real payment, email delivery, production SLA or Phase 7 closure is claimed.

Official references for verification (account-specific results still required): [OCI Always Free resources](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm), [OCI Free Tier](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier.htm), [ARM compute](https://docs.oracle.com/en-us/iaas/Content/Compute/References/arm.htm), [Terraform plan](https://developer.hashicorp.com/terraform/cli/commands/plan).
