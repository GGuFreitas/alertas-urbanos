# Buckets, funções Lambda e API pública. O Floci local aplica estes mesmos arquivos (infra/floci).
# Antes do apply na AWS: mvn -f funcoes/pom.xml package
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
  region            = var.regiao
  s3_use_path_style = var.s3_path_style
  default_tags {
    tags = { Projeto = "alertas-urbanos" }
  }
}

data "aws_caller_identity" "atual" {}

locals {
  funcoes = {
    miniatura = {
      classe    = "MiniaturaHandler"
      na_vpc    = false
      le        = ["fotos"]
      grava     = ["miniaturas"]
      variaveis = { BUCKET_MINIATURAS = aws_s3_bucket.arquivos["miniaturas"].bucket }
    }
    relatorio-mensal = {
      classe    = "RelatorioHandler"
      na_vpc    = true
      le        = []
      grava     = ["relatorios"]
      variaveis = merge(local.banco, { BUCKET_RELATORIOS = aws_s3_bucket.arquivos["relatorios"].bucket })
    }
    status-publico = {
      classe    = "StatusHandler"
      na_vpc    = true
      le        = []
      grava     = []
      variaveis = local.banco
    }
  }
  # Sem DB_PASSWORD, a função usa token do IAM.
  banco = merge(
    { DB_URL = var.db_url, DB_USER = var.db_usuario },
    var.db_senha == null ? {} : { DB_PASSWORD = var.db_senha },
  )
  # No Floci não há VPC, e estes recursos não são criados.
  redes = var.rede == null ? {} : { rds = var.rede }
}

# ---------- Buckets ----------

resource "aws_s3_bucket" "arquivos" {
  for_each = toset(["fotos", "miniaturas", "relatorios"])
  # O nome do bucket é único no mundo todo, por isso leva o número da conta.
  bucket        = "alertas-${each.key}-${data.aws_caller_identity.atual.account_id}"
  force_destroy = true # projeto de estudo: deixa o "terraform destroy" limpar tudo
}

resource "aws_s3_bucket_public_access_block" "arquivos" {
  for_each                = aws_s3_bucket.arquivos
  bucket                  = each.value.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_notification" "foto_enviada" {
  bucket = aws_s3_bucket.arquivos["fotos"].id
  lambda_function {
    lambda_function_arn = aws_lambda_alias.atual["miniatura"].arn
    events              = ["s3:ObjectCreated:*"]
  }
  depends_on = [aws_lambda_permission.s3]
}

# ---------- Permissões: cada função só alcança o que usa ----------

data "aws_iam_policy_document" "lambda_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["lambda.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "funcao" {
  for_each           = local.funcoes
  name               = "alertas-${each.key}"
  assume_role_policy = data.aws_iam_policy_document.lambda_assume.json
}

resource "aws_cloudwatch_log_group" "funcao" {
  for_each          = local.funcoes
  name              = "/aws/lambda/${each.key}"
  retention_in_days = 14
}

data "aws_iam_policy_document" "funcao" {
  for_each = local.funcoes

  statement {
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.funcao[each.key].arn}:*"]
  }

  dynamic "statement" {
    for_each = each.value.na_vpc ? local.redes : {}
    content {
      actions   = ["rds-db:connect"]
      resources = ["arn:aws:rds-db:${var.regiao}:${data.aws_caller_identity.atual.account_id}:dbuser:${statement.value.db_resource_id}/${var.db_usuario}"]
    }
  }

  dynamic "statement" {
    for_each = each.value.le
    content {
      actions   = ["s3:GetObject"]
      resources = ["${aws_s3_bucket.arquivos[statement.value].arn}/*"]
    }
  }

  dynamic "statement" {
    for_each = each.value.grava
    content {
      actions   = ["s3:PutObject"]
      resources = ["${aws_s3_bucket.arquivos[statement.value].arn}/*"]
    }
  }
}

resource "aws_iam_role_policy" "funcao" {
  for_each = local.funcoes
  name     = "minimo"
  role     = aws_iam_role.funcao[each.key].id
  policy   = data.aws_iam_policy_document.funcao[each.key].json
}

# Criar interface de rede na VPC. É a política pronta da AWS para isso.
resource "aws_iam_role_policy_attachment" "vpc" {
  for_each   = { for nome, f in local.funcoes : nome => f if f.na_vpc && var.rede != null }
  role       = aws_iam_role.funcao[each.key].name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSLambdaVPCAccessExecutionRole"
}

# ---------- Rede: as funções que leem o banco ficam na VPC dele ----------

resource "aws_security_group" "funcoes" {
  for_each    = local.redes
  name        = "alertas-funcoes"
  description = "Lambdas que leem o banco"
  vpc_id      = each.value.vpc_id
}

resource "aws_vpc_security_group_egress_rule" "banco" {
  for_each                     = local.redes
  security_group_id            = aws_security_group.funcoes[each.key].id
  referenced_security_group_id = each.value.db_security_group_id
  ip_protocol                  = "tcp"
  from_port                    = 5432
  to_port                      = 5432
}

resource "aws_vpc_security_group_ingress_rule" "banco" {
  for_each                     = local.redes
  security_group_id            = each.value.db_security_group_id
  referenced_security_group_id = aws_security_group.funcoes[each.key].id
  ip_protocol                  = "tcp"
  from_port                    = 5432
  to_port                      = 5432
}

# Caminho até o S3 sem NAT Gateway, que cobra por hora. Este endpoint é gratuito.
resource "aws_vpc_endpoint" "s3" {
  for_each        = local.redes
  vpc_id          = each.value.vpc_id
  service_name    = "com.amazonaws.${var.regiao}.s3"
  route_table_ids = each.value.route_table_ids
}

resource "aws_vpc_security_group_egress_rule" "s3" {
  for_each          = local.redes
  security_group_id = aws_security_group.funcoes[each.key].id
  prefix_list_id    = aws_vpc_endpoint.s3[each.key].prefix_list_id
  ip_protocol       = "tcp"
  from_port         = 443
  to_port           = 443
}

# ---------- Funções ----------

resource "aws_lambda_function" "funcao" {
  for_each         = local.funcoes
  function_name    = each.key
  role             = aws_iam_role.funcao[each.key].arn
  runtime          = "java21"
  handler          = "br.com.alertas.funcoes.${each.value.classe}"
  filename         = var.jar
  source_code_hash = filebase64sha256(var.jar)
  memory_size      = 512
  timeout          = 30
  publish          = true

  # Guarda a memória da função já iniciada e parte dela no cold start. Só vale para versão publicada,
  # por isso todos chamam o alias "atual", e não a função direto.
  snap_start {
    apply_on = "PublishedVersions"
  }

  environment {
    variables = merge(each.value.variaveis, { S3_PATH_STYLE = tostring(var.s3_path_style) })
  }

  dynamic "vpc_config" {
    for_each = each.value.na_vpc ? local.redes : {}
    content {
      subnet_ids         = vpc_config.value.subnet_ids
      security_group_ids = [aws_security_group.funcoes[vpc_config.key].id]
    }
  }

  depends_on = [aws_iam_role_policy.funcao, aws_iam_role_policy_attachment.vpc]
}

resource "aws_lambda_alias" "atual" {
  for_each         = local.funcoes
  name             = "atual"
  function_name    = aws_lambda_function.funcao[each.key].function_name
  function_version = aws_lambda_function.funcao[each.key].version
}

resource "aws_lambda_permission" "s3" {
  function_name  = aws_lambda_function.funcao["miniatura"].function_name
  qualifier      = aws_lambda_alias.atual["miniatura"].name
  action         = "lambda:InvokeFunction"
  principal      = "s3.amazonaws.com"
  source_arn     = aws_s3_bucket.arquivos["fotos"].arn
  source_account = data.aws_caller_identity.atual.account_id
}

# ---------- Relatório: dia 1, às 6h ----------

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
  name               = "alertas-agendador-relatorio"
  assume_role_policy = data.aws_iam_policy_document.agendador_assume.json
}

data "aws_iam_policy_document" "agendador" {
  statement {
    actions   = ["lambda:InvokeFunction"]
    resources = [aws_lambda_alias.atual["relatorio-mensal"].arn]
  }
}

resource "aws_iam_role_policy" "agendador" {
  name   = "invoca-relatorio"
  role   = aws_iam_role.agendador.id
  policy = data.aws_iam_policy_document.agendador.json
}

resource "aws_scheduler_schedule" "relatorio" {
  name                         = "relatorio-mensal"
  schedule_expression          = "cron(0 6 1 * ? *)"
  schedule_expression_timezone = "America/Sao_Paulo"

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = aws_lambda_alias.atual["relatorio-mensal"].arn
    role_arn = aws_iam_role.agendador.arn
    input    = "{}"
  }
}

# ---------- GET /status ----------

resource "aws_apigatewayv2_api" "publica" {
  name          = "alertas"
  protocol_type = "HTTP"
  tags          = var.tags_api
}

resource "aws_apigatewayv2_integration" "status" {
  api_id                 = aws_apigatewayv2_api.publica.id
  integration_type       = "AWS_PROXY"
  integration_uri        = aws_lambda_alias.atual["status-publico"].invoke_arn
  payload_format_version = "2.0"
}

resource "aws_apigatewayv2_route" "status" {
  api_id    = aws_apigatewayv2_api.publica.id
  route_key = "GET /status"
  target    = "integrations/${aws_apigatewayv2_integration.status.id}"
}

resource "aws_apigatewayv2_stage" "padrao" {
  api_id      = aws_apigatewayv2_api.publica.id
  name        = "$default"
  auto_deploy = true

  # A rota é aberta, e cada chamada abre uma conexão no banco. Este limite protege os dois.
  default_route_settings {
    throttling_rate_limit  = 10
    throttling_burst_limit = 20
  }
}

resource "aws_lambda_permission" "api" {
  function_name = aws_lambda_function.funcao["status-publico"].function_name
  qualifier     = aws_lambda_alias.atual["status-publico"].name
  action        = "lambda:InvokeFunction"
  principal     = "apigateway.amazonaws.com"
  source_arn    = "${aws_apigatewayv2_api.publica.execution_arn}/*/GET/status"
}
