#!/bin/sh
set -eu
umask 077
printf '%s' "${API_METRICS_KEY:-}" > /run/scrape/api
printf '%s' "${NOTIFICATION_METRICS_KEY:-}" > /run/scrape/notifications
unset API_METRICS_KEY NOTIFICATION_METRICS_KEY
exec /bin/prometheus --config.file=/etc/prometheus/prometheus.yml --storage.tsdb.path=/prometheus
