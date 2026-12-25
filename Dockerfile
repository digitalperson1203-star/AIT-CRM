FROM node:22-bookworm-slim AS ui
WORKDIR /build/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS server
WORKDIR /build/backend
COPY backend/pom.xml .
COPY backend/src src
COPY --from=ui /build/frontend/dist ../frontend/dist
RUN mvn -B -ntp package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=server /build/backend/target/sales-1.0.jar sales.jar
USER 10001:10001
EXPOSE 8766
ENTRYPOINT ["java","-jar","sales.jar"]
