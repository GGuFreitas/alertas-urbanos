# Floci que cria os próprios recursos ao subir, com o mesmo Terraform da AWS (infra/terraform).
# Contexto: a raiz do repositório.
FROM hashicorp/terraform:1.14 AS terraform
ENV TF_PLUGIN_CACHE_DIR=/infra/plugins
# O provider vai na imagem: subir o emulador não depende de baixar nada. São centenas de megabytes,
# por isso ele tem camada própria, que só muda junto com a versão travada.
WORKDIR /provider
COPY infra/terraform/fase-2-eventos/.terraform.lock.hcl .
RUN mkdir -p /infra/plugins \
 && echo '{"terraform":{"required_providers":{"aws":{"source":"hashicorp/aws","version":"~> 6.0"}}}}' > main.tf.json \
 && terraform init -input=false
COPY infra/terraform/fase-2-eventos /infra/fase-2-eventos
COPY infra/terraform/fase-3-serverless /infra/fase-3-serverless
RUN terraform -chdir=/infra/fase-2-eventos init -input=false \
 && terraform -chdir=/infra/fase-3-serverless init -input=false

# Sem as funções: usada nos testes da API e no Kubernetes.
FROM floci/floci:2.7.0-compat AS base
COPY --from=terraform /bin/terraform /usr/local/bin/terraform
COPY --from=terraform /infra/plugins /infra/plugins
# O Floci roda os scripts com o usuário 1001, que precisa gravar o estado do Terraform.
COPY --from=terraform --chown=1001:0 /infra/fase-2-eventos /infra/fase-2-eventos
COPY --from=terraform --chown=1001:0 /infra/fase-3-serverless /infra/fase-3-serverless
COPY config/dev.tfvars /infra/dev.tfvars
COPY infra/floci/criar-recursos.sh /etc/floci/init/ready.d/criar-recursos.sh
# O padrão, 30 s, não basta para o Terraform.
ENV FLOCI_STORAGE_MODE=memory FLOCI_INIT_HOOKS_TIMEOUT_SECONDS=300

# O provider chama o S3 também por <conta>.<endereço>. Só o root, antes do Floci, pode editar este arquivo.
ENTRYPOINT ["sh", "-c", "echo '127.0.0.1 000000000000.localhost' >> /etc/hosts && exec docker-entrypoint.sh \"$@\"", "floci"]
CMD ["/app/application", "-Dquarkus.http.host=0.0.0.0"]

FROM maven:3.9-eclipse-temurin-21 AS funcoes
WORKDIR /build
COPY funcoes/pom.xml .
RUN mvn -B -q dependency:go-offline
COPY funcoes/src src
RUN mvn -B -q package -DskipTests

# Com as funções: usada no Compose.
FROM base AS completo
COPY --from=funcoes /build/target/funcoes.jar /infra/funcoes.jar
