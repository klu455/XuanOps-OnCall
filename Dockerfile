FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B -DskipTests dependency:go-offline
COPY src ./src
RUN mvn -B package

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN apt-get update \
    && apt-get install --yes --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 xuanops \
    && install -d --owner=xuanops --group=xuanops /app/uploads
COPY --from=build /workspace/target/xuanops-oncall-1.0.0.jar /app/xuanops-oncall.jar
USER xuanops
EXPOSE 9900
ENV SPRING_PROFILES_ACTIVE=prod
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD curl --fail --silent http://localhost:9900/health/ready || exit 1
ENTRYPOINT ["java", "-jar", "/app/xuanops-oncall.jar"]
