# Etapa 1: compila. As dependências ficam numa camada própria para aproveitar o cache.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q package -DskipTests \
 && java -Djarmode=tools -jar target/app.jar extract --layers --destination extraido

# Etapa 2: só o necessário para rodar (sem Maven, sem JDK, sem código-fonte).
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /build/extraido/dependencies/ ./
COPY --from=build /build/extraido/spring-boot-loader/ ./
COPY --from=build /build/extraido/snapshot-dependencies/ ./
COPY --from=build /build/extraido/application/ ./
# UID numérico: o Kubernetes precisa dele para validar runAsNonRoot.
USER 10001
EXPOSE 8080
# A JVM calcula o heap a partir do limite de memória do container.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
