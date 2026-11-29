# Bounded remediation before Phase 5

The project owner authorized a final risk-based intervention rather than repeating broad audits indefinitely. The verified branch baseline was `2686fd0bbc1461c2965bc0645b37f0fb0b00842d` (CI #393). No phase reopening, new dependencies, migration changes, public API behavior changes or Phase 5 implementation is authorized by this work.

| Finding | Disposition and evidence |
| --- | --- |
| REV-01 / PORT-01 | Fixed: capture session generation at dispatch; reject cross-session 401 retries before token reuse and after refresh. |
| REV-02 / PORT-02 | Fixed: check pending retry eligibility under J with PostgreSQL time; retain same-session commercial and projection recovery semantics. Existing exhaustion test advances the due time explicitly rather than sleeping. |
| REV-03 / PORT-03 | Configuration candidate: API defaults to IPv4 loopback with explicit SERVER_ADDRESS override. Verify local listening address; no actual external-interface reachability test claimed. |
| REV-04 | OpenAPI descriptions distinguish cancellation from requesting a refund; no business behavior changes. |
| REV-08/09/10 | Candidate documentation reconciled: main status after integration, ERD BACK-01, ADR-030 attribution. Personal introduction remains absent. |
| REV-05 | Deferred: catalog metadata and publication visibility consistency under failed invalidation/concurrent cache refill. ADR-014 accepts bounded stale metadata; the strict visibility contract requires an explicit decision and focused reproduction if reopened. |
| REV-06 / PORT-05 | Deferred: potential delay from active claims occupying a recovery batch; no proven lost job. |
| REV-07 / PORT-04 | Documented: fixed demo seed dates in persistent databases; create a future event through the existing API without destructive volume resets. |
| PORT-06/09 | Existing intentional rate-limit policy and optional CI simplification remain unchanged. |
| PORT-07 | Full browser purchase/refund on the current stack remains unverified; use existing local smoke and manual browser flow, not a new E2E framework. |

## Regression evidence

RED: [CI #395](https://github.com/dab960405/tickeringsystem/actions/runs/46208530891) at `7089a32f505bb7cc29aecfca82babfcf6a17d246` reproduced the extra reservation request after account change (Angular 19/20) and an early claim with attemptCount=2 despite future next_attempt_at (Java integrations 199/200). GREEN: [CI #397](https://github.com/dab960405/tickeringsystem/actions/runs/46209293428) at `86de29f0bfecfb2acee3ccc007213a27fcc7a2eb`: 410 API units, 200 integrations, OperationWorkerIT 18/18, OrderPaymentFlowIT 37/37, zero failures/errors/skips; Maven/Spotless/JaCoCo, Angular 20/20/build/Prettier/Chrome route smoke and Python 14/14 all green. These results precede the configuration/documentation candidate; its exact-SHA CI remains required.

## Engineering basis and exit criteria

Use framework-native mechanisms rather than new subsystems: [Angular HTTP interceptors](https://angular.dev/guide/http/interceptors), [RFC 9110 §15.5.2](https://www.rfc-editor.org/rfc/rfc9110.html#section-15.5.2), [PostgreSQL 17 locking](https://www.postgresql.org/docs/17/explicit-locking.html) and [database clock](https://www.postgresql.org/docs/17/functions-datetime.html), [Spring Boot 3.5 server.address](https://docs.spring.io/spring-boot/3.5/appendix/application-properties/), [OpenAPI 3.1](https://spec.openapis.org/oas/v3.1.html). Project scope choices are not framework guarantees. Retaining unrestricted binding was rejected for the local demo; a configurable loopback default preserves a future deployment option without adding profiles. Changing refund business behavior was rejected in favor of accurate descriptions. The remaining risks are bounded portfolio debt, not automatic blockers for later work.

Require green CI for the exact final candidate and integrated main, verify the changed local listener and existing purchase/refund walkthrough on a suitable host, record remaining limitations, and stop broad remediation. No fresh full local/browser test is claimed. Phase 5 design/start require a separate decision.
