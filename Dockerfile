FROM node:24-alpine AS frontend-build

WORKDIR /build/frontend

COPY frontend/package.json frontend/package-lock.json ./

RUN npm ci

COPY frontend/ ./

RUN npm run build


FROM maven:3.9-eclipse-temurin-21 AS backend-build

WORKDIR /build/backend

COPY backend/pom.xml ./

RUN mvn -B dependency:go-offline

COPY backend/src ./src

COPY --from=frontend-build /build/frontend/dist/ ./src/main/resources/static/

RUN mvn -B clean package -DskipTests


FROM eclipse-temurin:21-jre-jammy AS runtime

WORKDIR /app

RUN groupadd --system krikbuzz && \
    useradd --system --gid krikbuzz --home-dir /app krikbuzz

COPY --from=backend-build --chown=krikbuzz:krikbuzz \
    /build/backend/target/krikbuzz-live-0.0.1-SNAPSHOT.jar \
    /app/app.jar

USER krikbuzz

ENV SPRING_PROFILES_ACTIVE=prod
ENV PORT=8080

EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=65.0", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]