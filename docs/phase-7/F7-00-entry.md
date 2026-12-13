# F7-00 — Phase 7 entry: cost-zero OCI portfolio deployment

**Date:** 2026-12-13 (America/Bogota). **Status:** OCI pilot direction selected; preparation in progress, detailed implementation and publication pending. **Baseline:** `main@2b11e1e9f2129dd82d2eab4a095b8e44fade6bba`.

The active direction is [ADR-033](../adr/ADR-033-phase-7-oci-portfolio.md), superseding the former temporary-session deployment plan. [Phase 6](../phase-6/F6-11-owner-closure-2026-12-04.md) remains closed. English and the permanent `main` branch remain the maintained governance conventions.

## Objective and scope

Deploy the existing eight-service Compose stack and Angular/server-side simulated payment experience to one OCI Always Free ARM64 host, with a strict USD 0 out-of-pocket budget and a desired 6–24 month portfolio horizon. Operate privately first; enable public HTTPS only after separate approval. Preserve all existing business contracts and local regression workflows. No real payments, real email, paid services, PAYG upgrade, managed replacements, Kubernetes, multi-host HA or Phase 8 work. No availability guarantee.

## Preparation checkpoint (2026-12-13)

| Work | Status and evidence |
| --- | --- |
| LAB-OCI-01 | Console access and MFA verified; Free Trial observed. Billing status and final eligibility still pending. |
| LAB-OCI-02 | Regional A1 trial limits 16 OCPU/96 GB and free block storage 200 GB at zero usage; AD capacity, object storage, IP/network, exact permanent eligibility and estimator pending. |
| LAB-OCI-03 | Seven external ARM64 manifests verified; Dockerfiles have no explicit architecture constraint; existing JAR compression libraries contain Linux aarch64 binaries; Angular static output and Python standard-library imports checked. Native execution and reproducible release pending. |
| LAB-OCI-04 | Next: local tool/IAM inventory; no credentials or resources created by this checkpoint. |
| LAB-OCI-05 onward | Network, IaC, host configuration, private deployment, delivery, public hardening, recovery and operation pending. |

## Design and execution sequence

| Stage | Required output |
| --- | --- |
| Z00 / G0 | Account, quotas, exact eligible shape/image, cost-zero review and authorized scope; no provisioning |
| Z01 / G1 | Exact-SHA CI, ARM64 release/manifests, immutable image and frontend identity; identify remaining native runtime checks |
| Z02 / G2 | Reviewed Terraform plan and approved network, identity, storage, resource lifecycle and cost; separate apply authorization |
| Z03 / G3 | Ansible configuration, idempotence, mount/reboot and host security |
| Z04 / G4 | Private full-stack health, purchase, notifications, native runtime, recovery and negative access tests |
| Z05 / G5 | Reviewed public gateway, synthetic bootstrap, authorization, HMAC, idempotency and abuse controls |
| Z06 / G6 | Restricted external HTTPS/Tunnel/DNS validation, no open internal ports; public exposure separately gated |
| Z07 / G7 | Protected monitoring, bounded logs, consistent encrypted backup and real restore evidence |
| Z08 / G8 | Capacity/stability on native 2 OCPU, observed costs and consumption; honest time windows |
| Z09 / G9 | Operational runbooks, rollback, suspension/retirement and owner acceptance |

## Revised acceptance map

The F7 identifiers remain for traceability; provider-specific and compulsory temporary-session teardown wording is replaced for the current persistent portfolio scope. No criterion is closed by the static checks alone.

| ID | Criterion | Evidence required | State |
| --- | --- | --- | --- |
| F7-A01 | Approved OCI design and zero-spend feasibility | ADR, reviewed exact design, eligibility, sizing, cost model and approval | Partial preparation |
| F7-A02 | Existing CI and repeatable release/delivery | Exact-SHA CI, immutable release, authorized manual delivery | Pending |
| F7-A03 | Reproducible scoped infrastructure | Terraform format/validate/plan, approval, inventory, authorized apply | Pending |
| F7-A04 | Secure identity, access, secrets and public gateway | Least privilege, permitted/denied access, no secret exposure, reviewed gateway and public controls | Pending |
| F7-A05 | Native ARM64 full stack and frontend | Eight health results, actual CPU/JRE/native compatibility, exact release evidence | Static checks only |
| F7-A06 | Complete simulated purchase and notification | Correlated reservation, payment, order, inventory, ticket, outbox, Kafka and MongoDB; local regressions | Pending cloud execution |
| F7-A07 | Operational visibility and recovery | Protected metrics/logs, persistence/restart, consistent backup and successful restore | Pending |
| F7-A08 | Effective cost control | Verified free eligibility, actual consumption and billing evidence; zero out-of-pocket cost for observed period | Pending |
| F7-A09 | Controlled persistent lifecycle, rollback and retirement | Verified persistence/restart; tested rollback and approved safe retirement plan; independent inventory/billing checks on actual retirement | Pending |
| F7-A10 | Reproducible documentation and public acceptance | Deployment/cost/runbooks, evidence, approved HTTPS release and owner closure | Pending |

Keep all evidence scoped to exact revisions and sanitized. Public release is not authorized by a private pilot or a successful build. No paid execution, resource creation or Phase 7 closure is claimed.
