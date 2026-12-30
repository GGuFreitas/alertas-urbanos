#!/usr/bin/env bash
# Percorre o sistema inteiro no Compose: leitura, alerta, foto, miniatura, relatório e status público.
# Antes: docker compose up --build -d   (o script espera tudo ficar pronto)
set -euo pipefail

API=http://localhost:8080
STATUS='http://localhost:4566/execute-api/alertas/$default/status'
# Um PNG de 1x1
FOTO=iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

campo() { sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p"; }
ok() { echo "ok   $1"; }
esperar() { # descrição, segundos, comando
  local fim=$((SECONDS + $2))
  until eval "$3" >/dev/null 2>&1; do
    if ((SECONDS >= fim)); then echo "ERRO $1" >&2; exit 1; fi
    sleep 1
  done
  ok "$1"
}
chamar() { curl -fsS -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' "$@"; }

esperar "API no ar" 120 "curl -fs $API/actuator/health/readiness"
esperar "funções publicadas" 180 "docker compose logs funcoes | grep 'status publico'"

REFRESH=$(curl -fsS "$API/api/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"operador@local.dev","senha":"operador123"}' | campo refreshToken)
TOKEN=$(curl -fsS "$API/api/auth/renovar" -H 'Content-Type: application/json' \
  -d "{\"refreshToken\":\"$REFRESH\"}" | campo token)
ok "login e renovação da sessão"
N=$(date +%s)
REGIAO=$(chamar "$API/api/regioes" -d "{\"nome\":\"Teste $N\",\"uf\":\"SP\"}" | campo id)

chamar "$API/api/sensores" -o /dev/null \
  -d "{\"codigo\":\"RIO-$N\",\"regiaoId\":\"$REGIAO\",\"tipo\":\"NIVEL_RIO\",\"limiteAlerta\":4}"
chamar "$API/api/leituras" -o /dev/null \
  -d "{\"sensor\":\"RIO-$N\",\"valor\":5.2,\"medidaEm\":\"$(date -u +%Y-%m-%dT%H:%M:%SZ)\"}"
esperar "leitura crítica virou alerta" 30 "chamar $API/api/alertas | grep 'RIO-$N mediu'"

OCORRENCIA=$(chamar "$API/api/ocorrencias" \
  -d "{\"regiaoId\":\"$REGIAO\",\"tipo\":\"NIVEL_RIO\",\"severidade\":\"ALTA\",\"descricao\":\"Teste\"}" | campo id)
echo "$FOTO" | base64 -d > "$TMP/foto.png"
URL=$(chamar "$API/api/ocorrencias/$OCORRENCIA/fotos" \
  -d "{\"tipo\":\"image/png\",\"tamanho\":$(wc -c < "$TMP/foto.png" | tr -d ' ')}" | campo url)
curl -fsS -X PUT -H 'Content-Type: image/png' --data-binary "@$TMP/foto.png" "$URL"
ok "foto enviada direto ao S3"
esperar "miniatura gerada pela Lambda" 90 \
  "chamar $API/api/ocorrencias/$OCORRENCIA/fotos | grep '\"miniaturaUrl\":\"http'"
curl -fsS "$(chamar "$API/api/ocorrencias/$OCORRENCIA/fotos" | campo miniaturaUrl)" -o "$TMP/mini.jpg"
[ "$(head -c 2 "$TMP/mini.jpg" | od -An -tx1 | tr -d ' \n')" = ffd8 ] || { echo "ERRO miniatura não é JPEG" >&2; exit 1; }
ok "miniatura é um JPEG"

MES=$(date -u +%Y-%m)
docker compose exec -T floci aws lambda invoke --function-name relatorio-mensal \
  --cli-binary-format raw-in-base64-out --payload "{\"mes\":\"$MES\"}" /dev/stdout > "$TMP/relatorio.log"
curl -fsS "$(chamar "$API/api/relatorios/$MES" | campo url)" | grep "SP,\"Teste $N\",1,0,1,0,0,1" >/dev/null \
  || { cat "$TMP/relatorio.log" >&2; echo "ERRO relatório" >&2; exit 1; }
ok "relatório mensal com a região"

esperar "status público sem login" 60 "curl -fsS '$STATUS' | tr -d ' ' | grep 'Teste$N\",\"abertas\":1'"
echo "tudo certo"
