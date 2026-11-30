# Build the pinned community releases during online preparation.
FROM golang:1.25-bookworm AS build-server
RUN git clone --depth 1 --branch RELEASE.2025-09-07T16-13-09Z https://github.com/minio/minio.git /src
WORKDIR /src
RUN go build -o /out/minio .

FROM golang:1.25-bookworm AS build-client
RUN git clone --depth 1 --branch RELEASE.2025-08-13T08-35-41Z https://github.com/minio/mc.git /src
WORKDIR /src
RUN go build -o /out/mc .

FROM ubuntu:24.04 AS server
COPY --from=build-server /out/minio /usr/local/bin/minio
COPY --from=build-server /src/LICENSE /usr/share/licenses/minio/LICENSE
ENTRYPOINT ["/usr/local/bin/minio"]

FROM ubuntu:24.04 AS client
COPY --from=build-client /out/mc /usr/local/bin/mc
COPY --from=build-client /src/LICENSE /usr/share/licenses/mc/LICENSE
ENTRYPOINT ["/usr/local/bin/mc"]
