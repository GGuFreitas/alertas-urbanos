#!/bin/sh
# Buckets da fase 3. As funções são publicadas depois, por funcoes/publicar-local.sh.
set -eu
for bucket in alertas-fotos alertas-miniaturas alertas-relatorios; do
  aws s3api create-bucket --bucket "$bucket" >/dev/null
done
echo "buckets criados"
