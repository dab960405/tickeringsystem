# ADR-032 — Phase 7 single-instance AWS EC2 rehosting

- **Status:** ACCEPTED architectural direction by the owner, 2026-12-05 (America/Bogota). Detailed design and execution are not approved by this record.
- **Baseline:** `main@e2ee5e39c7de5c07059d6da2b13152b768543c5c`, the Phase 6 closure documentation revision.
- **Scope:** Phase 7 deployment architecture and the corresponding scope change. No application contract, database migration, runtime configuration, CI workflow or cloud resource is changed by this record.

## Context

I closed Phase 6 for the verified local scope ([F6-11](../phase-6/F6-11-owner-closure-2026-12-04.md)). The eight-service Compose profile and host Angular/Python flow already demonstrate simulated purchases, notifications, observability and bounded recovery. My first cloud objective is to learn how to provision, secure, deploy, operate and remove an existing application using AWS, rather than redesign the application while learning infrastructure.

The original specification, section 19 and the Phase 7 roadmap, proposed ECS Fargate, RDS and ALB for temporary sessions, with S3/CloudFront and serverless services for other functions, and AWS-specific substitutions for Redis, Kafka and MongoDB. That approach would require revalidating session/revocation semantics, cache invalidation, event order and delivery, deduplication and notification access. Its cloud substitutions are no longer the Phase 7 target. The original specification remains historical provenance, not an instruction to implement both targets.

## Alternatives

| Alternative | Benefit | Trade-off |
| --- | --- | --- |
| Single EC2 host with Docker Compose | Preserves the stack and makes the first cloud session reproducible and understandable | Self-managed operating system, databases and broker; single failure domain |
| Managed container and data services | Delegates infrastructure operations and enables a later scaling path | More service configuration, cost and compatibility validation |
| AWS-native adapters and serverless migration | Teaches cloud-native integration and potentially usage-based economics | Requires substantial application and contract-sensitive changes |

## Decision

I select rehosting the entire existing Ticketing platform on **one temporary EC2 Linux instance**. The same PostgreSQL, Redis, Kafka, MongoDB, Ticketing API, Notification Service, Prometheus and Grafana services remain in Docker Compose. Angular and its server-side simulated payment flow must also be hosted on that instance. Packaging, serving and safe access are part of the detailed design; the existing local-only gateway must not be made public without a reviewed security design. The local environment remains the reference for regression testing. Session data is disposable and synthetic; no transfer of my existing local volumes is required.

I retain Terraform for session infrastructure, the existing automatic CI quality gates, manually authorized GitHub Actions deployment, private ECR image delivery as the planned registry, and GitHub-to-AWS OIDC with short-lived credentials. Detailed workflow and IAM design remain pending. No deployment on push or pull request. I require an explicit budget and execution decision before provisioning anything that can incur cost.

The original Phase 7 requirements for a real AWS session, reproducible deployment, successful CI/CD, cost documentation, evidence and independently verified teardown remain in force. The ECS/Fargate, RDS, ALB and AWS-native service substitutions are not required for this phase; additional compute hosts, managed replacements, permanent public hosting and Phase 8 are outside its scope. Future changes require a separate decision.

## Constraints and consequences

- Preserve the behavior and contracts established by earlier phases, including Redis authentication degradation, durable outbox, event identities, notification deduplication and ADR-031 health semantics.
- Use secure, minimal ingress, no public database/broker/metrics/admin ports, least privilege and distinct operator/deployment/runtime permissions. Prefer evaluating Systems Manager Session Manager and a controlled private browser path; the exact access mechanism remains open. Do not expose the simulated webhook signer or secrets to the browser or Internet.
- Size CPU, RAM, storage and architecture from the real stack and measurements. Use encrypted EBS; specify volume retention and deletion explicitly. A single EC2 instance, single Kafka broker and single database replicas do not provide HA or production readiness.
- Design secret generation, storage and rotation without plaintext Git, user data, workflow logs or unprotected Terraform state/plan artifacts.
- Keep the cloud and local projects isolated, including Compose project names, volumes and credentials. Retain named volumes during a session where required; export sanitized evidence before destructive cleanup.
- Estimate all session and residual costs using current regional prices, including compute, EBS, public IPv4, registry, network and logs. No claim of free operation or a verified credit balance. A budget alert is not a hard spending cap.
- Destroy session-owned infrastructure after the authorized session; verify separately using service inventories and billing. Do not destroy pre-existing account security or unrelated resources. Any proposed persistent project resource requires explicit approval and a documented lifecycle.
- No real payments, external email delivery, production claims or independent human review are implied.

## Source verification (consulted 2026-12-05)

These primary sources establish mechanisms, not proof of a deployed implementation:

- [EC2 connection options](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/connect.html) and [Session Manager](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager.html): managed access can avoid inbound administrative ports when its prerequisites are met.
- [EC2 EBS termination behavior](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/preserving-volumes-on-termination.html): volume deletion depends on configuration.
- [IAM OIDC federation](https://docs.aws.amazon.com/IAM/latest/UserGuide/id_roles_create_for-idp_oidc.html): constrain GitHub trust to the authorized repository and subject.
- [ECR private authentication](https://docs.aws.amazon.com/AmazonECR/latest/userguide/registry_auth.html): private image access requires IAM authorization.
- [Terraform state](https://developer.hashicorp.com/terraform/language/state) and [plan](https://developer.hashicorp.com/terraform/cli/commands/plan): state and saved plans require secure handling; a destroy plan concerns resources managed by that state.

Implementation-specific versions, account capabilities, permissions, capacity, prices and verification procedures must be established during detailed design under the [engineering verification policy](../engineering-decision-verification.md).

## Follow-up

See [F7-00](../phase-7/F7-00-entry.md) for the entry scope and acceptance gates. This record does not authorize cloud spending or mark Phase 7 complete.
