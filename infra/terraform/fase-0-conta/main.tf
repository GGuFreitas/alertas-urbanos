# Primeira coisa a criar na conta: alerta de custo e repositório de imagens.
terraform {
  required_version = ">= 1.9"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }
}

provider "aws" {
  region = var.regiao
  default_tags {
    tags = { Projeto = "alertas-urbanos" }
  }
}

variable "regiao" {
  type    = string
  default = "us-east-1"
}

variable "email_alerta" {
  type        = string
  description = "E-mail que recebe o aviso de custo"
}

variable "limite_mensal_usd" {
  type    = number
  default = 5
}

resource "aws_budgets_budget" "mensal" {
  name         = "alertas-urbanos-mensal"
  budget_type  = "COST"
  limit_amount = tostring(var.limite_mensal_usd)
  limit_unit   = "USD"
  time_unit    = "MONTHLY"

  # Sem isto, os créditos zeram o custo e o alerta nunca dispara.
  cost_types {
    include_credit = false
  }

  notification {
    comparison_operator        = "GREATER_THAN"
    threshold                  = 20
    threshold_type             = "PERCENTAGE"
    notification_type          = "ACTUAL"
    subscriber_email_addresses = [var.email_alerta]
  }

  notification {
    comparison_operator        = "GREATER_THAN"
    threshold                  = 100
    threshold_type             = "PERCENTAGE"
    notification_type          = "FORECASTED"
    subscriber_email_addresses = [var.email_alerta]
  }
}

resource "aws_ecr_repository" "api" {
  name                 = "alertas-api"
  image_tag_mutability = "IMMUTABLE"
  force_delete         = true # projeto de estudo: deixa o "terraform destroy" limpar tudo

  image_scanning_configuration {
    scan_on_push = true
  }
}

resource "aws_ecr_lifecycle_policy" "api" {
  repository = aws_ecr_repository.api.name
  policy = jsonencode({
    rules = [{
      rulePriority = 1
      description  = "Guarda so as 5 imagens mais recentes"
      selection    = { tagStatus = "any", countType = "imageCountMoreThan", countNumber = 5 }
      action       = { type = "expire" }
    }]
  })
}

output "ecr_url" {
  value = aws_ecr_repository.api.repository_url
}
