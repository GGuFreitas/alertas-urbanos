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
  description = "Use um usuário só com SELECT"
}

variable "db_senha" {
  type        = string
  sensitive   = true
  description = "Fica no estado do Terraform e nas variáveis da função. Não use a senha do dono do banco."
}
