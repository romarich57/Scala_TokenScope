# The JAR does not depend on the CPU: compile on the builder's platform, without emulation.
FROM --platform=$BUILDPLATFORM sbtscala/scala-sbt:eclipse-temurin-21.0.13.1_2_1.13.1_3.10.1 AS build

WORKDIR /workspace
COPY build.sbt ./
COPY project/ project/
RUN sbt -batch update
COPY src/ src/
RUN sbt -batch assembly

FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S -g 10001 tokenscope && adduser -S -D -H -u 10001 -G tokenscope tokenscope
WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/target/scala-*/tokenscope.jar /app/tokenscope.jar
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=20s --retries=6 \
  CMD wget -q -O /dev/null http://127.0.0.1:8080/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/tokenscope.jar"]
