# Terraform da fase 3 no Floci. Nada aqui é segredo.
# prod.tfvars.exemplo tem as mesmas variáveis, com os valores da AWS.
jar           = "/infra/funcoes.jar"
rede          = null # as funções alcançam o banco pela rede do Compose
db_url        = "jdbc:postgresql://db:5432/alertas"
db_usuario    = "alertas"
db_senha      = "alertas"
s3_path_style = true
# Endereço fixo no Floci: http://localhost:4566/execute-api/alertas/$default/status
tags_api = { "floci:override-id" = "alertas" }
