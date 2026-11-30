FROM ubuntu:24.04 AS server
COPY minio /usr/local/bin/minio
COPY minio-LICENSE /usr/share/licenses/minio/LICENSE
ENTRYPOINT ["/usr/local/bin/minio"]

FROM ubuntu:24.04 AS client
COPY mc /usr/local/bin/mc
COPY mc-LICENSE /usr/share/licenses/mc/LICENSE
ENTRYPOINT ["/usr/local/bin/mc"]
