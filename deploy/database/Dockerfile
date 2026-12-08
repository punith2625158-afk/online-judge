FROM postgres:16-alpine
# Use the distro-maintained privilege drop utility in the upstream entrypoint.
RUN set -eux; apk upgrade --no-cache; apk add --no-cache su-exec; \
    grep -F 'exec gosu postgres' /usr/local/bin/docker-entrypoint.sh; \
    sed -i 's/exec gosu postgres/exec su-exec postgres/' /usr/local/bin/docker-entrypoint.sh; \
    rm -f /usr/local/bin/gosu /usr/local/bin/su-exec; \
    /sbin/su-exec postgres id -u; \
    test "$( /sbin/su-exec postgres id -u )" != 0
