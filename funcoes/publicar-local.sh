#!/bin/sh
# Publica as funções no Floci. O equivalente na AWS é infra/terraform/fase-3-serverless.
# Pode rodar de novo: apaga e recria.
set -eu

CONTA=000000000000
PAPEL="arn:aws:iam::$CONTA:role/funcoes"
BANCO="DB_URL=$DB_URL,DB_USER=$DB_USER,DB_PASSWORD=$DB_PASSWORD"
arn() { echo "arn:aws:lambda:us-east-1:$CONTA:function:$1"; }

publicar() { # nome, classe, variáveis
  aws lambda delete-function --function-name "$1" 2>/dev/null || true
  aws lambda create-function --function-name "$1" --runtime java21 --role "$PAPEL" \
    --handler "br.com.alertas.funcoes.$2" --zip-file fileb:///funcoes/funcoes.jar \
    --timeout 30 --memory-size 512 --environment "Variables={S3_PATH_STYLE=true,$3}" >/dev/null
  aws lambda wait function-active-v2 --function-name "$1"
  echo "publicada: $1"
}

publicar miniatura MiniaturaHandler BUCKET_MINIATURAS=alertas-miniaturas
publicar relatorio-mensal RelatorioHandler "BUCKET_RELATORIOS=alertas-relatorios,$BANCO"
publicar status-publico StatusHandler "$BANCO"

aws s3api put-bucket-notification-configuration --bucket alertas-fotos --notification-configuration \
  "{\"LambdaFunctionConfigurations\":[{\"LambdaFunctionArn\":\"$(arn miniatura)\",\"Events\":[\"s3:ObjectCreated:*\"]}]}"

aws scheduler delete-schedule --name relatorio-mensal 2>/dev/null || true
aws scheduler create-schedule --name relatorio-mensal --flexible-time-window Mode=OFF \
  --schedule-expression 'cron(0 6 1 * ? *)' --schedule-expression-timezone America/Sao_Paulo \
  --target "{\"Arn\":\"$(arn relatorio-mensal)\",\"RoleArn\":\"$PAPEL\",\"Input\":\"{}\"}" >/dev/null

aws apigatewayv2 delete-api --api-id alertas 2>/dev/null || true
aws apigatewayv2 create-api --name alertas --protocol-type HTTP --tags floci:override-id=alertas \
  --route-key 'GET /status' --target "$(arn status-publico)" >/dev/null

echo "status publico: http://localhost:4566/execute-api/alertas/\$default/status"
