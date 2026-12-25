FROM otel/opentelemetry-collector-builder:0.135.0 AS builder
USER root
WORKDIR /src
COPY . /src
WORKDIR /src/distributions/otelcol-omni-gateway
RUN --mount=type=cache,target=/go/pkg/mod \
    GOWORK=off CGO_ENABLED=0 GOOS=linux /usr/local/bin/ocb --config=manifest.yaml

FROM alpine:3.20
RUN apk add --no-cache ca-certificates
COPY --from=builder /src/distributions/otelcol-omni-gateway/build/otelcol-omni-gateway /otelcol-omni-gateway
EXPOSE 4317 4318 8888 13133
ENTRYPOINT ["/otelcol-omni-gateway"]
CMD ["--config=/etc/otelcol/config.yaml"]
