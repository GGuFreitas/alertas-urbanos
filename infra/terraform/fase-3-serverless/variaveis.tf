# Os valores de cada ambiente estão em config/dev.tfvars e config/prod.tfvars.exemplo.

variable "regiao" {
  type    = string
  default = "us-east-1"
}

variable "jar" {
  type        = string
  default     = "../../../funcoes/target/funcoes.jar"
  description = "Gerado por: mvn -f funcoes/pom.xml package"
}

variable "rede" {
  type = object({
    vpc_id               = string
    subnet_ids           = list(string)
    route_table_ids      = list(string)
    db_security_group_id = string
    db_resource_id       = string
  })
  description = "Onde está o RDS, que precisa da autenticação do IAM ligada. Nulo só no Floci."
}

variable "db_url" {
  type        = string
  description = "Exemplo: jdbc:postgresql://host:5432/alertas"
}

variable "db_usuario" {
  type        = string
  default     = "alertas_funcoes"
  description = "Criado por infra/banco/usuario-funcoes.sql"
}

variable "db_senha" {
  type        = string
  default     = null
  description = "Só no Floci, onde o banco é um PostgreSQL comum."

  validation {
    condition     = (var.db_senha == null) != (var.rede == null)
    error_message = "Na AWS, informe rede e deixe db_senha nula: as funções entram com token do IAM. No Floci, o contrário."
  }
}

variable "s3_path_style" {
  type        = bool
  default     = false
  description = "Verdadeiro só no Floci, que não tem um endereço por bucket."
}

variable "tags_api" {
  type    = map(string)
  default = {}
}
