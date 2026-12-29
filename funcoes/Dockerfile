# Compila as funções e as publica no Floci. Só para o ambiente local: na AWS, quem publica é o Terraform.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q package -DskipTests

# Esta imagem já traz a AWS CLI.
FROM floci/floci:2.7.0-compat
WORKDIR /funcoes
COPY --from=build /build/target/funcoes.jar .
COPY publicar-local.sh .
ENTRYPOINT ["sh", "/funcoes/publicar-local.sh"]
