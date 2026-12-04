# Provisioned Grafana dashboard

Grafana queries the existing Prometheus collector over Compose DNS. Grafana has its own local admin credential and a project-scoped data volume. Datasource and dashboard definitions are read-only files in Git with stable UIDs so that fresh projects and recreated containers resolve the same dashboard URL. The dashboard shows scrape availability and cumulative delivery counters; an attempt is counted before MongoDB records the notification. An unavailable scrape target measures loss of monitoring contact, independently of delivery correctness.

Provisioning follows the [Grafana file provisioning reference](https://grafana.com/docs/grafana/latest/administration/provisioning/).

## Verification

On 2026-12-04 the eight-service Compose project passed 34 purchase checks for order `bce53ef2-ef59-4ead-b1e7-e1735278d0eb` and returned two distinct notification IDs. The anonymous dashboard API request received 401. The verifier fetched the authenticated dashboard, executed its three provisioned panel queries through Grafana and found the expected publication and attempt counts in the purchase window. Notification scrape availability changed from 1 to 0 and back to 1 during a service stop and restart. API scrape availability stayed at 1 in those observations. Dashboard queries passed again after Grafana container recreation. The checks cover the served dashboard and its query results. Browser rendering was not exercised locally.

CI repeats these checks after the purchase smoke, including verifying that the recreated container uses the same Grafana database file. Local Python regression passed 11 tooling and 11 gateway tests.
