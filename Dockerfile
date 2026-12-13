# syntax=docker/dockerfile:1
# One image, one URL: the React build is packed into the Spring Boot jar as static files.
# Build from the repository root:  docker build -t flow .
# Tests are not run here (CI runs ./mvnw verify on every pull request).

# --- 1. Frontend: frontend/ -> dist ------------------------------------------------------------------------------
# TODO: uncomment when frontend/ is merged.
# FROM node:22-alpine AS frontend
# WORKDIR /app/frontend
# COPY frontend/package.json frontend/package-lock.json ./
# RUN npm ci
# COPY frontend/ ./
# RUN npm run build

# --- 2. Backend: jar with the frontend inside ------------------------------------------------------------------
# Base images are pinned by exact version and digest: the same Dockerfile always builds on the same OS and JDK.
# To update: docker buildx imagetools inspect eclipse-temurin:<new tag>, then replace tag and digest together.
FROM eclipse-temurin:21.0.13_9-jdk-noble@sha256:bc12ebd88ffa6dda0092940e179365b05aef8d813b867f9df5a1f168c9a44feb AS backend
WORKDIR /app/backend
# Dependencies first, so they stay cached while only the sources change.
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
RUN ./mvnw --batch-mode --no-transfer-progress dependency:go-offline
COPY backend/src src
# TODO: uncomment when frontend/ is merged.
# COPY --from=frontend /app/frontend/dist src/main/resources/static
RUN ./mvnw --batch-mode --no-transfer-progress -DskipTests -Dspotless.check.skip=true package \
    && cp target/flow-backend-*.jar /app/app.jar

# --- 3. Runtime: JRE only ----------------------------------------------------------------------------------------
# glibc-based image on purpose: the native ONNX Runtime library does not load on Alpine (musl).
FROM eclipse-temurin:21.0.13_9-jre-noble@sha256:b4f9d2a0bc273417cf5219b7b832bbf0493ed500b7b57d5001d9f83374659060
WORKDIR /app
RUN (command -v curl >/dev/null 2>&1 \
        || (apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*)) \
    && groupadd --system flow \
    && useradd --system --gid flow --home-dir /app flow \
    && chown -R flow:flow /app
COPY --chown=flow:flow --from=backend /app/app.jar app.jar
USER flow
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1
# Configuration comes from the environment (see .env.example): SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME,
# SPRING_DATASOURCE_PASSWORD, JWT_SECRET, FLOW_ADMIN_EMAIL, FLOW_ADMIN_PASSWORD.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]
