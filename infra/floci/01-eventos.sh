#!/bin/sh
# Cria no Floci os mesmos recursos de infra/terraform/fase-2-eventos.
# Roda no Compose, no Kubernetes e nos testes de integração.
set -eu

arn() { echo "arn:aws:$1:us-east-1:000000000000:$2"; }

for fila in leituras alertas-notificacoes verificacoes; do
  aws sqs create-queue --queue-name "$fila-dlq" >/dev/null
  # Depois de 3 tentativas sem sucesso, a mensagem vai para a DLQ.
  aws sqs create-queue --queue-name "$fila" --attributes \
    "{\"RedrivePolicy\":\"{\\\"deadLetterTargetArn\\\":\\\"$(arn sqs "$fila-dlq")\\\",\\\"maxReceiveCount\\\":3}\"}" >/dev/null
done

aws sns create-topic --name alertas >/dev/null
aws sns subscribe --topic-arn "$(arn sns alertas)" --protocol sqs \
  --notification-endpoint "$(arn sqs alertas-notificacoes)" \
  --attributes RawMessageDelivery=true >/dev/null

aws scheduler create-schedule --name verifica-sensores \
  --schedule-expression 'rate(15 minutes)' --flexible-time-window Mode=OFF \
  --target "{\"Arn\":\"$(arn sqs verificacoes)\",\"RoleArn\":\"arn:aws:iam::000000000000:role/agendador\",\"Input\":\"{}\"}" >/dev/null

echo "filas, topico e agendamento criados"
