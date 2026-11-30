FROM golang:1.25-bookworm AS builder
ARG FG_GOPROXY=https://proxy.golang.org|direct
ENV GOPROXY=$FG_GOPROXY
WORKDIR /src
COPY . .
RUN go test ./internal/friendsgram/accounts && bash -e ./build.sh && \
    go build -o teamgramd/bin/friendsgram-admin ./cmd/friendsgram-admin
FROM ubuntu:24.04
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    ffmpeg psmisc ca-certificates && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=builder /src/teamgramd/ ./
ENTRYPOINT ["/bin/bash", "/app/docker/entrypoint.sh"]
