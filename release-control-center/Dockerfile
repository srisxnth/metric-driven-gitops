# syntax=docker/dockerfile:1.7
# Build context: repository root.  docker build -f release-control-center/Dockerfile .
# Produces one immutable image: React bundle served by the Spring Boot jar (report §5.7).

# ---- 1. Frontend (npm workspaces, locked dependencies: REQ-Q08) -------------------------------------
FROM node:22.11.0-alpine3.20 AS ui
WORKDIR /src
COPY package.json package-lock.json tsconfig.base.json ./
COPY packages/design-system packages/design-system
COPY release-control-center/frontend release-control-center/frontend
COPY cloudcart/frontend/package.json cloudcart/frontend/package.json
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund -w release-control-center-ui -w @gitops/design-system
RUN npm run build -w release-control-center-ui

# ---- 2. Backend ------------------------------------------------------------------------------------
FROM maven:3.9.9-eclipse-temurin-21 AS jar
WORKDIR /src
COPY release-control-center/backend/pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY release-control-center/backend/src src
COPY --from=ui /src/release-control-center/frontend/dist src/main/resources/static
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -DskipTests package \
 && java -Djarmode=layertools -jar target/release-control-center.jar extract --destination /layers

# ---- 3. Runtime: distroless, non-root, no shell ------------------------------------------------------
FROM gcr.io/distroless/java21-debian12:nonroot
WORKDIR /app
COPY --from=jar /layers/dependencies/ ./
COPY --from=jar /layers/spring-boot-loader/ ./
COPY --from=jar /layers/snapshot-dependencies/ ./
COPY --from=jar /layers/application/ ./
ARG GIT_SHA=local
ARG VERSION=dev
LABEL org.opencontainers.image.source="https://github.com/srisxnth/metric-driven-gitops" \
      org.opencontainers.image.revision="${GIT_SHA}" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.licenses="MIT"
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" GIT_SHA=${GIT_SHA}
EXPOSE 8090
USER 65532:65532
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
