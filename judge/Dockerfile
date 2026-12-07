FROM eclipse-temurin:21-jdk
WORKDIR /work
COPY entrypoint.sh /usr/local/bin/judge-entrypoint
RUN chmod 0555 /usr/local/bin/judge-entrypoint
USER 65532:65532
ENTRYPOINT ["/usr/local/bin/judge-entrypoint"]
