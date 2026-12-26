FROM golang:1.26-alpine AS builder
ARG GOPROXY=https://goproxy.cn,direct
ENV GOPROXY=${GOPROXY}
WORKDIR /src
COPY go.mod go.sum ./
RUN go mod download
COPY . .
RUN CGO_ENABLED=0 GOOS=linux go build -buildvcs=false -o /out/davis-agent ./cmd/davis-agent

FROM alpine:3.20
RUN apk add --no-cache ca-certificates tzdata
WORKDIR /app
COPY --from=builder /out/davis-agent /app/davis-agent
COPY config/config.yaml /app/config/config.yaml
EXPOSE 8090
ENTRYPOINT ["/app/davis-agent", "-conf", "/app/config/config.yaml"]
