FROM otel/opentelemetry-collector-contrib:0.123.0 AS collector
FROM alpine:3.22
COPY --from=collector /otelcol-contrib /otelcol-contrib
USER 10001:10001
HEALTHCHECK --interval=10s --timeout=3s --start-period=10s --retries=6 \
  CMD wget -q -O /dev/null http://127.0.0.1:13133/ || exit 1
ENTRYPOINT ["/bin/sh", "-c", "if [ -z \"$TELEMETRY_TOKEN\" ]; then echo 'TELEMETRY_TOKEN must be configured' >&2; exit 1; fi; exec /otelcol-contrib --config=/etc/otelcol-contrib/config.yaml"]
