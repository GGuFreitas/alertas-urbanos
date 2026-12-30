#!/bin/sh
# O Floci roda isto ao subir. Só depois ele fica pronto.
set -eu
export AWS_ENDPOINT_URL=http://localhost:4566 AWS_REGION=us-east-1
export AWS_ACCESS_KEY_ID=test AWS_SECRET_ACCESS_KEY=test TF_IN_AUTOMATION=1

aplicar() { # pasta e opções
  pasta=/infra/$1; shift
  rm -f "$pasta"/terraform.tfstate* "$pasta"/plano   # o Floci recomeça vazio, e o estado também
  # O plano tem mais de mil linhas. No log ficam só o andamento e os erros.
  terraform -chdir="$pasta" plan -input=false -no-color -out=plano "$@" >/dev/null
  terraform -chdir="$pasta" apply -input=false -no-color plano
}

# Na imagem sem as funções, só os buckets da fase 3.
alvo=
[ -f /infra/funcoes.jar ] || alvo=-target=aws_s3_bucket.arquivos

aplicar fase-2-eventos &
eventos=$!
aplicar fase-3-serverless -var-file=/infra/dev.tfvars $alvo
wait $eventos
