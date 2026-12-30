# Filas, tópico e agendamento. O Floci local aplica este mesmo arquivo (infra/floci).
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
  default     = null
  description = "Recebe os alertas por e-mail. A AWS pede confirmação antes de enviar."
}

locals {
  filas = toset(["leituras", "alertas-notificacoes", "verificacoes"])
}

resource "aws_sqs_queue" "dlq" {
  for_each                  = local.filas
  name                      = "${each.key}-dlq"
  message_retention_seconds = 14 * 24 * 60 * 60 # o máximo: dá tempo de investigar
}

resource "aws_sqs_queue" "fila" {
  for_each = local.filas
  name     = each.key
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.dlq[each.key].arn
    maxReceiveCount     = 3
  })
}

resource "aws_sns_topic" "alertas" {
  name = "alertas"
}

resource "aws_sns_topic_subscription" "fila" {
  topic_arn            = aws_sns_topic.alertas.arn
  protocol             = "sqs"
  endpoint             = aws_sqs_queue.fila["alertas-notificacoes"].arn
  raw_message_delivery = true
}

resource "aws_sns_topic_subscription" "email" {
  count     = var.email_alerta == null ? 0 : 1
  topic_arn = aws_sns_topic.alertas.arn
  protocol  = "email"
  endpoint  = var.email_alerta
}

# Sem esta permissão, o SNS não consegue entregar na fila, e nada avisa.
data "aws_iam_policy_document" "sns_na_fila" {
  statement {
    actions   = ["sqs:SendMessage"]
    resources = [aws_sqs_queue.fila["alertas-notificacoes"].arn]
    principals {
      type        = "Service"
      identifiers = ["sns.amazonaws.com"]
    }
    condition {
      test     = "ArnEquals"
      variable = "aws:SourceArn"
      values   = [aws_sns_topic.alertas.arn]
    }
  }
}

resource "aws_sqs_queue_policy" "sns_na_fila" {
  queue_url = aws_sqs_queue.fila["alertas-notificacoes"].id
  policy    = data.aws_iam_policy_document.sns_na_fila.json
}

data "aws_iam_policy_document" "agendador_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["scheduler.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "agendador" {
  name               = "alertas-agendador"
  assume_role_policy = data.aws_iam_policy_document.agendador_assume.json
}

data "aws_iam_policy_document" "agendador" {
  statement {
    actions   = ["sqs:SendMessage"]
    resources = [aws_sqs_queue.fila["verificacoes"].arn]
  }
}

resource "aws_iam_role_policy" "agendador" {
  name   = "envia-para-verificacoes"
  role   = aws_iam_role.agendador.id
  policy = data.aws_iam_policy_document.agendador.json
}

resource "aws_scheduler_schedule" "verifica_sensores" {
  name                = "verifica-sensores"
  schedule_expression = "rate(15 minutes)"

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = aws_sqs_queue.fila["verificacoes"].arn
    role_arn = aws_iam_role.agendador.arn
    input    = "{}"
  }
}

output "topico_arn" {
  description = "Valor de ALERTAS_TOPICO_ARN no worker"
  value       = aws_sns_topic.alertas.arn
}
