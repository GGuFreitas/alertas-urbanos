variable "regiao" {
  type    = string
  default = "us-east-1"
}

variable "jar" {
  type        = string
  default     = "../../../funcoes/target/funcoes.jar"
  description = "Gerado por: mvn -f funcoes package"
}

variable "vpc_id" {
  type        = string
  description = "VPC onde está o banco"
}

variable "subnet_ids" {
  type        = list(string)
  description = "Sub-redes privadas para as funções que leem o banco"
}

variable "route_table_ids" {
  type        = list(string)
  description = "Tabelas de rota dessas sub-redes, para o endpoint do S3"
}

variable "db_security_group_id" {
  type = string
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

variable "db_resource_id" {
  type        = string
  description = "DbiResourceId do RDS, como db-ABC123. O banco precisa da autenticação do IAM ligada."
}
