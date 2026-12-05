# F7-00 — Phase 7 entry: EC2 rehosting

**Date:** 2026-12-05 (America/Bogota). **Status:** Direction accepted; detailed design pending. **Baseline:** `main@e2ee5e39c7de5c07059d6da2b13152b768543c5c`.

I selected the single-instance EC2 architecture in [ADR-032](../adr/ADR-032-phase-7-ec2-rehosting.md) after accepting [Phase 6](../phase-6/F6-11-owner-closure-2026-12-04.md). I retain `main` as the permanent branch and English for maintained project documents under [ADR-025](../adr/ADR-025-english-only-project-policy.md) and [ADR-030](../adr/ADR-030-single-maintainer-governance.md). This entry records scope, not an approved implementation design.

## Objective

Deploy the existing complete Ticketing platform to one temporary AWS EC2 Linux instance, preserving its functional contracts and local operation. Learn infrastructure provisioning, networking, security, container delivery, observability, cost control and verified cleanup. Do not redesign the domain or substitute the existing data and messaging services merely to adopt AWS-native technologies.

## Scope

- One EC2 host running the eight existing Compose services plus the Angular frontend and server-side simulated payment flow.
- Terraform-managed session infrastructure, documented state/bootstrap lifecycle, secure networking, identity, storage, access and secrets.
- Keep existing automatic CI gates; design manual delivery with ECR, OIDC, exact revision/image identity and authorized deployment/cleanup.
- Verify a complete simulated purchase and notification, observability, negative access controls and local regressions.
- Document deployment and costs in `docs/deployment.md` and `docs/cost-log.md`; capture redacted screenshots/video, commands, CI run IDs, resource inventory and cost evidence.
- Teardown with independent resource checks and later billing reconciliation.

Non-goals: ECS/Fargate, RDS, managed Kafka/Redis/MongoDB replacements, serverless adapters, Kubernetes, multiple application hosts, HA, real payment/email, permanent production hosting, Phase 8 and changes to approved business contracts. Any change requires a new decision.

## Design handoff (no implementation yet)

| Work item | Required design output |
| --- | --- |
| F7-01 | Inspect exact-SHA code, Dockerfiles, Compose, profiles, gateway and CI; identify only necessary deployment adaptations. |
| F7-02 | Account prerequisites, region and x86/ARM compatibility, measured instance and EBS sizing, pricing and maximum authorized session cost. |
| F7-03 | Network and access diagrams, ingress/egress matrix, private administration/browser access, protected metrics, secret lifecycle, least-privilege IAM and OIDC trust. |
| F7-04 | Terraform file/module tree, provider versions, state protection, bootstrap and teardown, tags, resource inventory and rollback. |
| F7-05 | Deployment workflow, private registry, immutable image identifiers, frontend packaging, server-side simulator safety, preflight, host bootstrap and repeatable commands. |
| F7-06 | Verification and troubleshooting runbooks, data persistence within session, rollback, independent cleanup checks, cost log and evidence plan. |

The identifiers are planning labels, not completed milestones. The detailed designer may reorder them based on dependencies. Require copy-ready commands, context, expected results and stop conditions. Prefer a controlled access path over exposing the local-only simulator. Verify how the browser can complete the flow without leaking signing secrets. Validate Docker port exposure, restart behavior and least privilege rather than assuming the local profile is cloud-safe unchanged.

## Acceptance map

All criteria are pending unless explicitly indicated; a local result does not establish cloud acceptance.

| ID | Criterion | Evidence required | State |
| --- | --- | --- | --- |
| F7-A01 | Approved EC2 design and bounded budget | Accepted detailed plan, ADR, account/region/sizing/pricing review | Direction accepted; detailed design pending |
| F7-A02 | Existing CI preserved and cloud delivery configured | Exact-SHA successful CI and manual deployment workflow runs; no automatic AWS deployment | Pending |
| F7-A03 | Reproducible, scoped infrastructure | Terraform validation and reviewed plan, resource inventory, successful authorized apply | Pending |
| F7-A04 | Secure identity, access and secrets | OIDC scope, runtime permissions, verified permitted/denied access, no secret leakage | Pending |
| F7-A05 | Complete stack deployed on one EC2 host | Eight service health results and working frontend; exact image/revision evidence | Pending |
| F7-A06 | Complete simulated purchase and notification | Correlated reservation, payment, order, inventory, ticket, outbox, Kafka and MongoDB; local regression evidence | Pending |
| F7-A07 | Operational visibility and recovery procedure | Protected metrics, dashboards, logs, rollback/runbook evidence | Pending |
| F7-A08 | Controlled costs | Pre-session estimate, budget authorization, actual cost/credits and billing reconciliation in cost-log | Pending |
| F7-A09 | Verified session teardown | Reviewed destruction, empty session state or explained residuals, independent AWS service/region checks, no unauthorized resources left | Pending |
| F7-A10 | Reproducible documentation and evidence | deployment.md, cost-log.md, redacted screenshots/video and owner closure record | Pending |

## Gates

1. Direction accepted (this entry).
2. Detailed design and risk review; owner approves region, topology, instance sizing, access, state, cost ceiling and remaining decisions.
3. Separately authorized implementation with code/documentation increments and exact-SHA CI.
4. Explicit authorization for the paid or credit-funded session, including cleanup and deadline.
5. Execute, verify, preserve evidence and destroy only session-owned resources.
6. Reconcile costs and record formal owner closure against every acceptance criterion.

No cloud deployment, spend, implementation or independent review is claimed. Phase 7 remains open. Phase 8 remains outside this scope.
